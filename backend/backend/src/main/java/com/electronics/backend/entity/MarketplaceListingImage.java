package com.electronics.backend.entity;
import jakarta.persistence.*;
import lombok.Getter; import lombok.Setter; import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp; import java.time.LocalDateTime;
@Entity @Table(name="marketplace_listing_images") @Getter @Setter @NoArgsConstructor
public class MarketplaceListingImage {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="listing_id",nullable=false) private MarketplaceListing listing;
 @Column(name="image_url",nullable=false,length=1000) private String imageUrl;
 @Column(name="sort_order",nullable=false) private Integer sortOrder=0;
 @CreationTimestamp @Column(name="created_at",nullable=false,updatable=false) private LocalDateTime createdAt;
}
