package com.electronics.backend.entity;

import jakarta.persistence.*;
import lombok.Getter; import lombok.Setter; import lombok.NoArgsConstructor;

@Entity
@Table(name="emi_offer_installments", uniqueConstraints=@UniqueConstraint(name="uk_emi_offer_installment",columnNames={"offer_id","months"}))
@Getter
@Setter
@NoArgsConstructor
public class EmiOfferInstallment {
    @Id
    @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch=FetchType.LAZY,optional=false)
    @JoinColumn(name="offer_id",nullable=false)
    private EmiOffer offer;

    @Column(name="months",nullable=false)
    private Integer months;
}
