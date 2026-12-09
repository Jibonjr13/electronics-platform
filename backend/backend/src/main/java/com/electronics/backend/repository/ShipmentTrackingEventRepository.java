
package com.electronics.backend.repository;

import com.electronics.backend.entity.ShipmentTrackingEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShipmentTrackingEventRepository
        extends JpaRepository<ShipmentTrackingEvent, Long> {

    List<ShipmentTrackingEvent> findAllByShipmentIdOrderByCreatedAtAsc(
            Long shipmentId
    );
}
