package com.nova.storefront.service;

import com.nova.catalog.dto.ProductResponse;
import com.nova.catalog.repository.*;
import com.nova.catalog.service.CategoryTreeService;
import com.nova.storefront.dto.*;
import com.nova.storefront.entity.*;
import com.nova.storefront.repository.*;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Service
public class HomepageService {
    private final HomepageSectionRepository sections;
    private final ProductPlacementRepository placements;
    private final ProductRepository products;
    private final CategoryRepository categories;
    private final BrandRepository brands;
    private final CategoryTreeService tree;
    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper mapper;
    public HomepageService(HomepageSectionRepository sections, ProductPlacementRepository placements, ProductRepository products,
        CategoryRepository categories, BrandRepository brands, CategoryTreeService tree, NamedParameterJdbcTemplate jdbc, ObjectMapper mapper) {
        this.sections=sections; this.placements=placements; this.products=products; this.categories=categories;
        this.brands=brands; this.tree=tree; this.jdbc=jdbc; this.mapper=mapper;
    }
    @Transactional(readOnly=true)
    public List<SectionResponse> homepage() {
        return sections.findAllByActiveTrueOrderByDisplayOrderAscIdAsc().stream().map(s->response(s,true)).toList();
    }
    @Transactional(readOnly=true)
    public List<SectionResponse> adminSections() {
        return sections.findAllByOrderByDisplayOrderAscIdAsc().stream().map(s->response(s,false)).toList();
    }
    @Transactional(readOnly=true)
    public SectionResponse section(String slug, int page, int size) {
        if (page<0 || size<1 || size>48) throw bad("Invalid page or size.");
        var s=sections.findBySlug(slug).filter(HomepageSection::isActive).orElseThrow(()->missing("Section"));
        var base=response(s,false);
        return new SectionResponse(base.id(),base.title(),base.slug(),base.description(),base.sectionType(),base.selectionMode(),
          base.displayOrder(),base.active(),base.maxProducts(),base.layoutType(),base.configuration(),select(s,base.configuration(),page,size));
    }
    @Transactional(readOnly=true)
    public SectionResponse preview(Long id, SectionRequest r) {
        validate(r);
        if (id!=null && !sections.existsById(id)) throw missing("Section");
        var s=new HomepageSection();
        s.setPreviewId(id);
        var c=r.configuration()==null?new SectionRequest.Configuration(null,null,null,null):r.configuration();
        s.update(r.title(),r.slug(),r.description()==null?"":r.description(),r.sectionType(),r.selectionMode(),
            r.displayOrder(),r.active(),r.maxProducts(),r.layoutType(),mapper.writeValueAsString(c));
        return response(s,true);
    }
    @Transactional
    public SectionResponse save(Long id, SectionRequest r) {
        validate(r);
        HomepageSection s=id==null?new HomepageSection():sections.findById(id).orElseThrow(()->missing("Section"));
        sections.findBySlug(r.slug()).filter(x->!Objects.equals(x.getId(),id)).ifPresent(x->{throw conflict("Section slug already exists.");});
        if (id!=null && !"MANUAL".equals(r.selectionMode()) && !placements.findAllBySectionIdOrderByDisplayPriorityAscProductIdAsc(id).isEmpty())
            throw conflict("Remove manual products before changing the selection mode.");
        var config=r.configuration()==null?new SectionRequest.Configuration(null,null,null,null):r.configuration();
        s.update(r.title().strip(),r.slug(),r.description()==null?"":r.description().strip(),r.sectionType(),r.selectionMode(),
          r.displayOrder(),r.active(),r.maxProducts(),r.layoutType(),mapper.writeValueAsString(config));
        return response(sections.save(s),false);
    }
    @Transactional
    public void delete(long id) {
        var s=sections.findById(id).orElseThrow(()->missing("Section"));
        if (!"CUSTOM_COLLECTION".equals(s.getSectionType())) throw conflict("Built-in sections can be disabled.");
        placements.deleteBySectionId(id);
        sections.delete(s);
    }
    @Transactional
    public void reorder(List<Long> ids) {
        var all=sections.findAll();
        if (ids==null || ids.size()!=all.size() || new HashSet<>(ids).size()!=ids.size()
                || !new HashSet<>(ids).equals(all.stream().map(HomepageSection::getId).collect(Collectors.toSet())))
            throw bad("Provide each section exactly once.");
        var byId=all.stream().collect(Collectors.toMap(HomepageSection::getId,x->x));
        for(int i=0;i<ids.size();i++) byId.get(ids.get(i)).setDisplayOrder(i*10);
    }
    public record LayoutItem(long id, boolean active) {}
    @Transactional
    public void layout(List<LayoutItem> items) {
        var all=sections.findAll();
        if (items==null || items.size()!=all.size() || items.stream().anyMatch(Objects::isNull)
            || !items.stream().map(LayoutItem::id).collect(Collectors.toSet())
                .equals(all.stream().map(HomepageSection::getId).collect(Collectors.toSet())))
            throw bad("Provide each section exactly once.");
        var byId=all.stream().collect(Collectors.toMap(HomepageSection::getId,x->x));
        for(int i=0;i<items.size();i++) {
            var s=byId.get(items.get(i).id()); s.setDisplayOrder(i*10); s.setActive(items.get(i).active());
        }
    }
    @Transactional
    public void addProduct(long sectionId, long productId, int priority, Instant start, Instant end) {
        var s=sections.findById(sectionId).orElseThrow(()->missing("Section"));
        if (!"MANUAL".equals(s.getSelectionMode()) || priority<0 || priority>1000000
                || (start!=null && end!=null && !end.isAfter(start))) throw bad("Invalid manual placement.");
        if (!products.existsById(productId)) throw missing("Product");
        if (placements.existsByProductIdAndSectionId(productId,sectionId)) throw conflict("Product is already in this section.");
        placements.save(new ProductPlacement(productId,sectionId,priority,start,end));
    }
    @Transactional
    public void removeProduct(long sectionId,long productId) { placements.deleteByProductIdAndSectionId(productId,sectionId); }
    @Transactional(readOnly=true)
    public List<ManualProduct> manualProducts(long sectionId) {
        if(!sections.existsById(sectionId)) throw missing("Section");
        var rows=placements.findAllBySectionIdOrderByDisplayPriorityAscProductIdAsc(sectionId);
        var byId=products.findAllById(rows.stream().map(ProductPlacement::getProductId).toList()).stream()
            .collect(Collectors.toMap(x->x.getId(),x->x));
        return rows.stream().filter(x->byId.containsKey(x.getProductId()))
            .map(x->new ManualProduct(com.nova.catalog.dto.AdminProductResponse.from(byId.get(x.getProductId())),
                x.getDisplayPriority(),x.getStartAt(),x.getEndAt())).toList();
    }
    public record ManualProduct(com.nova.catalog.dto.AdminProductResponse product,int displayPriority,Instant startAt,Instant endAt) {}
    private void validate(SectionRequest r) {
        String expected=switch(r.sectionType()) {
            case "FEATURED" -> "MANUAL";
            case "NEW_ARRIVALS","TRENDING","BEST_SELLERS","SPECIAL_OFFERS","SHOP_BY_CATEGORY","SHOP_BY_BRAND" -> "AUTO";
            default -> r.selectionMode();
        };
        if (!expected.equals(r.selectionMode())) throw bad("Selection mode does not match section type.");
        var c=r.configuration();
        if (c!=null && c.seeAllPath()!=null && !c.seeAllPath().isBlank()
            && !c.seeAllPath().matches("/(?:category/[a-z0-9-]+|brand/[a-z0-9-]+|beauty|brands)"))
            throw bad("See All must link to a supported NOVA page.");
        if ("CATEGORY".equals(r.selectionMode()) && (c==null || c.targetSlug()==null ||
                categories.findBySlugAndActiveTrue(c.targetSlug()).filter(x->x.isShowOnStorefront()).isEmpty()))
            throw bad("Choose a visible category.");
        if ("BRAND".equals(r.selectionMode()) && (c==null || c.targetSlug()==null ||
                brands.findBySlugAndActiveTrue(c.targetSlug()).filter(x->x.isShowOnStorefront()).isEmpty()))
            throw bad("Choose a visible brand.");
        if ("CUSTOM_COLLECTION".equals(r.sectionType()) && "AUTO".equals(r.selectionMode()))
            throw bad("Custom collections require manual, category or brand selection.");
    }
    private SectionResponse response(HomepageSection s, boolean includeProducts) {
        SectionRequest.Configuration config=mapper.readValue(s.getConfiguration(),SectionRequest.Configuration.class);
        return new SectionResponse(s.getId(),s.getTitle(),s.getSlug(),s.getDescription(),s.getSectionType(),s.getSelectionMode(),
            s.getDisplayOrder(),s.isActive(),s.getMaxProducts(),s.getLayoutType(),config,
            includeProducts?select(s,config,0,s.getMaxProducts()):List.of());
    }
    private List<ProductResponse> select(HomepageSection s, SectionRequest.Configuration c, int page, int size) {
        if (Set.of("SHOP_BY_CATEGORY","SHOP_BY_BRAND").contains(s.getSectionType())) return List.of();
        int offset=page*size;
        if (offset>=s.getMaxProducts()) return List.of();
        var now=Instant.now();
        var args=new HashMap<String,Object>();
        args.put("now",java.sql.Timestamp.from(now)); args.put("section",s.getId());
        args.put("limit",Math.min(size,s.getMaxProducts()-offset)); args.put("offset",offset);
        args.put("since",java.sql.Timestamp.from(now.minus(Duration.ofDays(c==null || c.windowDays()==null?30:c.windowDays()))));
        args.put("arrival",java.sql.Timestamp.from(now.minus(Duration.ofDays(c==null || c.newArrivalDays()==null?7:c.newArrivalDays()))));
        String from=" FROM products p ";
        String where=" WHERE p.active=true AND p.publication_status='PUBLISHED' AND p.show_on_homepage=true ";
        String order=" ORDER BY p.display_priority ASC,p.id ASC ";
        if ("MANUAL".equals(s.getSelectionMode())) {
            from+=" JOIN product_placements pp ON pp.product_id=p.id ";
            where+=" AND pp.section_id=:section AND pp.is_active=true AND (pp.start_at IS NULL OR pp.start_at<=:now) AND (pp.end_at IS NULL OR pp.end_at>:now) ";
            order=" ORDER BY pp.display_priority ASC,p.display_priority ASC,p.id ASC ";
        } else if ("CATEGORY".equals(s.getSelectionMode())) {
            if(c==null || c.targetSlug()==null || categories.findBySlugAndActiveTrue(c.targetSlug()).filter(x->x.isShowOnStorefront()).isEmpty()) return List.of();
            args.put("categories",tree.categoryTreeSlugs(c.targetSlug()));
            where+=" AND p.category_slug IN (:categories) ";
        } else if ("BRAND".equals(s.getSelectionMode())) {
            if(c==null || c.targetSlug()==null) return List.of();
            var brand=brands.findBySlugAndActiveTrue(c.targetSlug()).filter(x->x.isShowOnStorefront());
            if(brand.isEmpty()) return List.of();
            args.put("brand",brand.get().getName());
            where+=" AND lower(p.brand)=lower(:brand) ";
        } else switch(s.getSectionType()) {
            case "NEW_ARRIVALS" -> {where+=" AND p.published_at>=:arrival AND p.published_at<=:now "; order=" ORDER BY p.published_at DESC,p.display_priority ASC,p.id ASC ";}
            case "SPECIAL_OFFERS" -> {where+=" AND p.offer_price IS NOT NULL AND p.offer_price<p.price AND p.offer_start_at<=:now AND p.offer_end_at>:now ";}
            case "BEST_SELLERS" -> {
                from+=" JOIN (SELECT oi.product_id,sum(oi.quantity) qty FROM order_items oi JOIN orders o ON o.id=oi.order_id WHERE o.status='FULFILLED' GROUP BY oi.product_id) sales ON sales.product_id=p.id ";
                order=" ORDER BY sales.qty DESC,p.display_priority ASC,p.id ASC ";
            }
            case "TRENDING" -> {
                from+=" LEFT JOIN (SELECT product_id,count(*) n FROM product_view_events WHERE viewed_at>=:since GROUP BY product_id) v ON v.product_id=p.id ";
                from+=" LEFT JOIN (SELECT oi.product_id,sum(oi.quantity) n FROM order_items oi JOIN orders o ON o.id=oi.order_id WHERE o.status='FULFILLED' AND o.updated_at>=:since GROUP BY oi.product_id) sales ON sales.product_id=p.id ";
                where+=" AND (coalesce(v.n,0)+coalesce(sales.n,0))>0 ";
                order=" ORDER BY (coalesce(v.n,0)+coalesce(sales.n,0)) DESC,p.display_priority ASC,p.id ASC ";
            }
            default -> { return List.of(); }
        }
        List<Long> ids=jdbc.queryForList("SELECT p.id"+from+where+order+" LIMIT :limit OFFSET :offset",args,Long.class);
        var byId=products.findAllById(ids).stream().collect(Collectors.toMap(x->x.getId(),x->x));
        return ids.stream().filter(byId::containsKey).map(byId::get).map(ProductResponse::from).toList();
    }
    private static ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
    private static ResponseStatusException missing(String m){return new ResponseStatusException(HttpStatus.NOT_FOUND,m+" not found.");}
    private static ResponseStatusException conflict(String m){return new ResponseStatusException(HttpStatus.CONFLICT,m);}
}
