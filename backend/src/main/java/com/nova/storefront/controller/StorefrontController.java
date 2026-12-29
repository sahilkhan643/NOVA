package com.nova.storefront.controller;
import com.nova.storefront.dto.*;
import com.nova.storefront.service.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class StorefrontController {
    private final HomepageService home; private final PlacementService placement;
    private final StorefrontVisibilityService visibility; private final ProductViewService views;
    public StorefrontController(HomepageService home,PlacementService placement,StorefrontVisibilityService visibility,ProductViewService views) {
        this.home=home;this.placement=placement;this.visibility=visibility;this.views=views;
    }
    @GetMapping("/storefront/homepage") public List<SectionResponse> homepage(){return home.homepage();}
    @GetMapping("/storefront/sections/{slug}/products")
    public SectionResponse section(@PathVariable String slug,@RequestParam(defaultValue="0") int page,
                                    @RequestParam(defaultValue="24") int size){return home.section(slug,page,size);}
    @PostMapping("/storefront/products/{id}/view") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void view(@PathVariable long id,@Valid @RequestBody ViewRequest request){views.record(id,request.sessionId());}
    public record ViewRequest(@NotNull UUID sessionId) {}
    @GetMapping("/admin/products/{id}/placements") public PlacementResponse get(@PathVariable long id){return placement.get(id);}
    @PutMapping("/admin/products/{id}/placements") public PlacementResponse put(@PathVariable long id,@Valid @RequestBody PlacementRequest r){return placement.apply(id,r);}
    @PatchMapping("/admin/products/{id}/visibility") public PlacementResponse patch(@PathVariable long id,@Valid @RequestBody ProductVisibilityPatch r){
        var old=placement.get(id);
        return placement.apply(id,new PlacementRequest(
            r.publicationStatus()==null?old.publicationStatus():r.publicationStatus(),
            r.showOnHomepage()==null?old.showOnHomepage():r.showOnHomepage(),
            r.showOnCategory()==null?old.showOnCategory():r.showOnCategory(),
            r.showOnBrand()==null?old.showOnBrand():r.showOnBrand(),
            r.displayPriority()==null?old.displayPriority():r.displayPriority(),
            r.publicationStatus()!=null && !"PUBLISHED".equals(r.publicationStatus()) ? null : old.scheduledPublishAt(),
            old.sectionIds(),old.offerPrice(),old.offerStartAt(),old.offerEndAt(),old.offerSource()));
    }
    @GetMapping("/admin/homepage/sections") public List<SectionResponse> sections(){return home.adminSections();}
    public record PreviewRequest(Long sectionId,@Valid @NotNull SectionRequest section) {}
    @PostMapping("/admin/homepage/sections/preview")
    public SectionResponse preview(@Valid @RequestBody PreviewRequest r){return home.preview(r.sectionId(),r.section());}
    @PostMapping("/admin/homepage/sections") @ResponseStatus(HttpStatus.CREATED)
    public SectionResponse create(@Valid @RequestBody SectionRequest r){return home.save(null,r);}
    @PutMapping("/admin/homepage/sections/{id}")
    public SectionResponse update(@PathVariable long id,@Valid @RequestBody SectionRequest r){return home.save(id,r);}
    @DeleteMapping("/admin/homepage/sections/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id){home.delete(id);}
    @PatchMapping("/admin/homepage/sections/reorder") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reorder(@RequestBody List<@Positive Long> ids){home.reorder(ids);}
    @PatchMapping("/admin/homepage/sections/layout") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void layout(@RequestBody List<HomepageService.LayoutItem> items){home.layout(items);}
    public record ProductVisibilityPatch(Boolean showOnHomepage,Boolean showOnCategory,Boolean showOnBrand,
        @Pattern(regexp="DRAFT|PUBLISHED|ARCHIVED") String publicationStatus,
        @Min(0) @Max(1000000) Integer displayPriority) {}
    public record AddProduct(@Positive long productId,@Min(0) @Max(1000000) int displayPriority,Instant startAt,Instant endAt) {}
    @GetMapping("/admin/homepage/sections/{id}/products")
    public List<HomepageService.ManualProduct> products(@PathVariable long id){return home.manualProducts(id);}
    @PostMapping("/admin/homepage/sections/{id}/products") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void add(@PathVariable long id,@Valid @RequestBody AddProduct r){home.addProduct(id,r.productId(),r.displayPriority(),r.startAt(),r.endAt());}
    @DeleteMapping("/admin/homepage/sections/{id}/products/{productId}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable long id,@PathVariable long productId){home.removeProduct(id,productId);}
    @GetMapping("/admin/storefront/{kind}") public List<StorefrontVisibilityService.Item> visibility(@PathVariable String kind){
        return switch(kind){case "categories"->visibility.categories();case "brands"->visibility.brands();
            default->throw new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND);};
    }
    public record VisibilityRequest(@NotNull Boolean visible) {}
    @PatchMapping("/admin/storefront/{kind}/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void visibility(@PathVariable String kind,@PathVariable long id,@Valid @RequestBody VisibilityRequest r){visibility.set(kind,id,r.visible());}
}
