
package com.electronics.backend.repository;

import com.electronics.backend.entity.RefundInvestigationEvent;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RefundInvestigationEventRepository
    extends JpaRepository<RefundInvestigationEvent, Long> {

    List<RefundInvestigationEvent>
    findAllByInvestigation_IdOrderByCreatedAtAsc(
        Long investigationId
    );
}
