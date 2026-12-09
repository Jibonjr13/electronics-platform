
package com.electronics.backend.repository;

import com.electronics.backend.entity.RefundInvestigation;
import com.electronics.backend.enums.RefundInvestigationStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

public interface RefundInvestigationRepository
    extends JpaRepository<RefundInvestigation, Long> {

    Optional<RefundInvestigation>
    findByPaymentTransaction_Id(Long transactionId);

    List<RefundInvestigation>
    findAllByStatusOrderByCreatedAtAsc(
        RefundInvestigationStatus status
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT ri
        FROM RefundInvestigation ri
        WHERE ri.id = :id
    """)
    Optional<RefundInvestigation> findByIdForUpdate(
        @Param("id") Long id
    );


    Page<RefundInvestigation> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<RefundInvestigation> findAllByAssignedTo_IdOrderByCreatedAtDesc(Long technicianId, Pageable pageable);

    Optional<RefundInvestigation> findByIdAndAssignedTo_Id(Long id, Long technicianId);

    Page<RefundInvestigation> findAllByStatusOrderByCreatedAtDesc(
            RefundInvestigationStatus status,
            Pageable pageable
    );
}
