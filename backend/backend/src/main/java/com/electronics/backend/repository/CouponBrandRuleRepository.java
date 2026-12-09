package com.electronics.backend.repository;

import com.electronics.backend.entity.CouponBrandRule;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CouponBrandRuleRepository
        extends JpaRepository<CouponBrandRule, Long> {

    List<CouponBrandRule> findAllByCoupon_Id(Long couponId);

    List<CouponBrandRule> findAllByCoupon_IdAndExcluded(
        Long couponId,
        boolean excluded
    );

    boolean existsByCoupon_IdAndBrand_IdAndExcluded(
        Long couponId,
        Long brandId,
        boolean excluded
    );

    void deleteAllByCoupon_Id(Long couponId);
}