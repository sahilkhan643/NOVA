package com.nova.storefront.service;
import com.nova.catalog.repository.ProductRepository;
import java.time.Instant;
import org.springframework.cache.CacheManager;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
public class ScheduledPublicationService {
    private final ProductRepository products;
    private final CacheManager caches;
    private final PlacementService placement;
    public ScheduledPublicationService(ProductRepository products, CacheManager caches, PlacementService placement) {
        this.products=products; this.caches=caches; this.placement=placement;
    }
    @Scheduled(fixedDelay=15000)
    @Transactional
    public void publishDue() {
        var now=Instant.now();
        var due=products.findAllByPublicationStatusAndActiveFalseAndScheduledPublishAtLessThanEqual("PUBLISHED",now);
        for (var p:due) {
            try {
                placement.validatePublication(p);
                p.publishDue(now);
            } catch (org.springframework.web.server.ResponseStatusException invalid) {
                p.configurePlacement("DRAFT",p.isShowOnHomepage(),p.isShowOnCategory(),p.isShowOnBrand(),
                    p.getDisplayPriority(),null,p.getOfferPrice(),p.getOfferStartAt(),p.getOfferEndAt(),p.getOfferSource(),now);
            }
        }
        if (!due.isEmpty()) for (String name:java.util.List.of("catalog-products","catalog-product","search-suggestions","storefront-homepage")) {
            var cache=caches.getCache(name); if(cache!=null) cache.clear();
        }
    }
}
