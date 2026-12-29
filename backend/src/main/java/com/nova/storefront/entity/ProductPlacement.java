package com.nova.storefront.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="product_placements", uniqueConstraints=@UniqueConstraint(columnNames={"product_id","section_id"}))
public class ProductPlacement {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(name="product_id", nullable=false) private Long productId;
    @Column(name="section_id", nullable=false) private Long sectionId;
    @Column(name="display_priority", nullable=false) private int displayPriority;
    @Column(name="is_active", nullable=false) private boolean active = true;
    @Column(name="start_at") private Instant startAt;
    @Column(name="end_at") private Instant endAt;
    @Column(name="created_at", nullable=false) private Instant createdAt=Instant.now();
    @Column(name="updated_at", nullable=false) private Instant updatedAt=Instant.now();
    protected ProductPlacement() {}
    public ProductPlacement(Long productId, Long sectionId, int priority, Instant start, Instant end) {
        this.productId=productId; this.sectionId=sectionId; this.displayPriority=priority; this.startAt=start; this.endAt=end;
    }
    public void setDisplayPriority(int priority) { displayPriority=priority; updatedAt=Instant.now(); }
    public Long getProductId(){return productId;} public Long getSectionId(){return sectionId;}
    public int getDisplayPriority(){return displayPriority;} public boolean isActive(){return active;}
    public Instant getStartAt(){return startAt;} public Instant getEndAt(){return endAt;}
}
