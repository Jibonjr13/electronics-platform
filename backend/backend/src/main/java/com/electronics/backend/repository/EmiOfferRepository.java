package com.electronics.backend.repository;

import com.electronics.backend.entity.EmiOffer;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface EmiOfferRepository extends JpaRepository<EmiOffer, Long> {
    List<EmiOffer> findAllByOrderByCreatedAtDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from EmiOffer e where e.id = :id")
    Optional<EmiOffer> findByIdForUpdate(@Param("id") Long id);
}
