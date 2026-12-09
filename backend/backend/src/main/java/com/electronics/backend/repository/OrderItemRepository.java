
package com.electronics.backend.repository;

import com.electronics.backend.entity.OrderItem;

import org.springframework.data.jpa.repository.JpaRepository;

import com.electronics.backend.dto.AdminTopSellingProductResponse;
import com.electronics.backend.enums.OrderStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface OrderItemRepository
        extends JpaRepository<OrderItem, Long> {

    List<OrderItem> findAllByOrderId(Long orderId);


    @Query("""
            SELECT new com.electronics.backend.dto.AdminTopSellingProductResponse(
                p.id,
                p.name,
                p.sku,
                SUM(oi.quantity)
            )
            FROM OrderItem oi
            JOIN oi.product p
            JOIN oi.order o
            WHERE o.status NOT IN :excludedStatuses
            GROUP BY p.id, p.name, p.sku
            ORDER BY SUM(oi.quantity) DESC
            """)
    List<AdminTopSellingProductResponse> findTopSellingProducts(
            @Param("excludedStatuses") List<OrderStatus> excludedStatuses,
            Pageable pageable
    );
}
