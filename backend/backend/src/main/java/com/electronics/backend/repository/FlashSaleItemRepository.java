package com.electronics.backend.repository;

import com.electronics.backend.entity.FlashSaleItem;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.*;

public interface FlashSaleItemRepository extends JpaRepository<FlashSaleItem, Long> {

    @Query("""
        select i
        from FlashSaleItem i
        join fetch i.product p
        join fetch i.campaign c
        where c.status = 'ACTIVE'
          and c.startsAt <= :now
          and c.endsAt > :now
          and p.isActive = true
        order by i.id
        """)
    List<FlashSaleItem> findActive(@Param("now") LocalDateTime now);

    @Query("""
        select i
        from FlashSaleItem i
        join fetch i.campaign c
        where i.product.id in :productIds
          and c.status = 'ACTIVE'
          and c.startsAt <= :now
          and c.endsAt > :now
        """)
    List<FlashSaleItem> findActiveByProductIds(
        @Param("productIds") List<Long> productIds,
        @Param("now") LocalDateTime now
    );

    @Query("""
        select i
        from FlashSaleItem i
        join fetch i.campaign c
        where i.product.id = :productId
          and c.status = 'ACTIVE'
          and c.startsAt <= :now
          and c.endsAt > :now
        """)
    Optional<FlashSaleItem> findActiveForProduct(
        @Param("productId") Long productId,
        @Param("now") LocalDateTime now
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select i
        from FlashSaleItem i
        join fetch i.campaign c
        where i.product.id = :pid
          and c.status = 'ACTIVE'
          and c.startsAt <= :now
          and c.endsAt > :now
        """)
    Optional<FlashSaleItem> findActiveForProductForUpdate(
        @Param("pid") Long productId,
        @Param("now") LocalDateTime now
    );

    @Query("""
        select count(i)
        from FlashSaleItem i
        where i.product.id = :productId
          and i.campaign.status = 'ACTIVE'
          and i.campaign.id <> :campaignId
          and i.campaign.startsAt < :endsAt
          and i.campaign.endsAt > :startsAt
        """)
    long countOverlappingActiveCampaign(
        @Param("productId") Long productId,
        @Param("campaignId") Long campaignId,
        @Param("startsAt") LocalDateTime startsAt,
        @Param("endsAt") LocalDateTime endsAt
    );

    List<FlashSaleItem> findAllByCampaign_Id(Long campaignId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from FlashSaleItem i where i.id = :id")
    Optional<FlashSaleItem> findByIdForUpdate(@Param("id") Long id);
}