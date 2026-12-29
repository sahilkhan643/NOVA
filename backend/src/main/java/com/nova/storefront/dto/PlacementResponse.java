package com.nova.storefront.dto;
import com.nova.catalog.entity.Product;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
public record PlacementResponse(String publicationStatus, boolean showOnHomepage, boolean showOnCategory,
    boolean showOnBrand, int displayPriority, Instant scheduledPublishAt, List<Long> sectionIds,
    BigDecimal offerPrice, Instant offerStartAt, Instant offerEndAt, String offerSource) {
    public static PlacementResponse from(Product p, List<Long> ids) {
        return new PlacementResponse(p.getPublicationStatus(),p.isShowOnHomepage(),p.isShowOnCategory(),p.isShowOnBrand(),
          p.getDisplayPriority(),p.getScheduledPublishAt(),ids,p.getOfferPrice(),p.getOfferStartAt(),p.getOfferEndAt(),p.getOfferSource());
    }
}
