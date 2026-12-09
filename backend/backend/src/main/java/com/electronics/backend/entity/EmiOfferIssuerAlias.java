package com.electronics.backend.entity;

import jakarta.persistence.*;
import lombok.Getter; import lombok.Setter; import lombok.NoArgsConstructor;

@Entity
@Table(name="emi_offer_issuer_aliases", uniqueConstraints=@UniqueConstraint(name="uk_emi_offer_alias",columnNames={"offer_id","normalized_alias"}), indexes=@Index(name="idx_emi_offer_alias_normalized",columnList="normalized_alias"))
@Getter
@Setter
@NoArgsConstructor
public class EmiOfferIssuerAlias {
    @Id
    @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch=FetchType.LAZY,optional=false)
    @JoinColumn(name="offer_id",nullable=false)
    private EmiOffer offer;

    @Column(name="alias_value",nullable=false,length=100)
    private String aliasValue;

    @Column(name="normalized_alias",nullable=false,length=100)
    private String normalizedAlias;
}
