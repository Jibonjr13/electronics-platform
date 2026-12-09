
package com.electronics.backend.repository;

import com.electronics.backend.entity.Shipment;
import com.electronics.backend.enums.ShipmentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ShipmentRepository extends JpaRepository<Shipment, Long> {

    Optional<Shipment> findByOrderId(Long orderId);

    @Query("""
        SELECT s FROM Shipment s
        WHERE s.order.id = :orderId
        AND s.order.user.id = :userId
    """)
    Optional<Shipment> findByOrderAndUser(
            @Param("orderId") Long orderId,
            @Param("userId") Long userId
    );

    Optional<Shipment> findByTrackingNumber(String trackingNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Shipment s WHERE s.order.id = :orderId")
    Optional<Shipment> findByOrderIdForUpdate(@Param("orderId") Long orderId);

    Page<Shipment> findAllByStatus(
            ShipmentStatus status,
            Pageable pageable
    );
}
