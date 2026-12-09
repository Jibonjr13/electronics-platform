package com.electronics.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "emi_offers", indexes = @Index(name = "idx_emi_offers_status_dates", columnList = "status, starts_at, ends_at"))
@Getter
@Setter
@NoArgsConstructor
public class EmiOffer {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name="issuer_code", nullable=false, length=40)
    private String issuerCode;

    @Column(name="issuer_name", nullable=false, length=120)
    private String issuerName;

    @Column(name="offer_name", nullable=false, length=160)
    private String offerName;

    @Column(name="minimum_amount", nullable=false, precision=12, scale=2)
    private BigDecimal minimumAmount;

    @Column(name="interest_rate", nullable=false, precision=5, scale=2)
    private BigDecimal interestRate = BigDecimal.ZERO;

    @Column(name="starts_at", nullable=false)
    private LocalDateTime startsAt;

    @Column(name="ends_at", nullable=false)
    private LocalDateTime endsAt;

    @Column(nullable=false, length=20)
    private String status = "ACTIVE";

    @OneToMany(mappedBy="offer", cascade=CascadeType.ALL, orphanRemoval=true)
    private List<EmiOfferInstallment> installments = new ArrayList<>();

    @OneToMany(mappedBy="offer", cascade=CascadeType.ALL, orphanRemoval=true)
    private List<EmiOfferIssuerAlias> issuerAliases = new ArrayList<>();

    @Column(name="eligible_product_ids", length=2000)
    private String eligibleProductIds;

    @Column(name="excluded_product_ids", length=2000)
    private String excludedProductIds;

    @Column(name="eligible_category_ids", length=2000)
    private String eligibleCategoryIds;

    @Column(name="excluded_category_ids", length=2000)
    private String excludedCategoryIds;

    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="created_by")
    private User createdBy;

    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="updated_by")
    private User updatedBy;

    @CreationTimestamp @Column(name="created_at", nullable=false, updatable=false)
    private LocalDateTime createdAt;

    @UpdateTimestamp @Column(name="updated_at", nullable=false)
    private LocalDateTime updatedAt;
}
