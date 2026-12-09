
package com.electronics.backend.repository;

import com.electronics.backend.entity.Order;
import com.electronics.backend.enums.OrderStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.electronics.backend.dto.AdminOrderSummaryResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long>, JpaSpecificationExecutor<Order> {

    Optional<Order> findByOrderNumber(String orderNumber);

    Optional<Order> findByCheckoutIdempotencyKey(
        String checkoutIdempotencyKey
    );

    boolean existsByCheckoutIdempotencyKey(
        String checkoutIdempotencyKey
    );

    List<Order> findAllByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<Order> findTopByUser_IdOrderByCreatedAtDesc(Long userId);

    Optional<Order> findByIdAndUserId(Long id, Long userId);

    List<Order> findAllByStatusAndExpiresAtBefore(
        OrderStatus status,
        LocalDateTime expiresAt
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :orderId")
    Optional<Order> findByIdForUpdate(
        @Param("orderId") Long orderId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT o FROM Order o
        WHERE o.checkoutIdempotencyKey = :key
    """)
    Optional<Order> findByCheckoutIdempotencyKeyForUpdate(
        @Param("key") String key
    );


    List<Order> findTop100ByStatusAndExpiresAtBeforeOrderByExpiresAtAsc(
            OrderStatus status,
            LocalDateTime expiresAt
    );



    @Query("""
            SELECT o.status, COUNT(o.id)
            FROM Order o
            GROUP BY o.status
            """)
    List<Object[]> countOrdersByStatus();

    @Query("""
            SELECT new com.electronics.backend.dto.AdminOrderSummaryResponse(
                o.id,
                o.orderNumber,
                u.name,
                u.email,
                o.status,
                o.totalAmount,
                o.currency,
                o.createdAt
            )
            FROM Order o
            JOIN o.user u
            ORDER BY o.createdAt DESC
            """)
    List<AdminOrderSummaryResponse> findRecentOrders(Pageable pageable);

}
