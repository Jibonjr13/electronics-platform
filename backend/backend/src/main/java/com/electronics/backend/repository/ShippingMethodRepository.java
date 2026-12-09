
package com.electronics.backend.repository;

import com.electronics.backend.entity.ShippingMethod;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ShippingMethodRepository
        extends JpaRepository<ShippingMethod, Long> {

    List<ShippingMethod> findAllByActiveTrueOrderByDeliveryChargeAsc();

    Optional<ShippingMethod> findByIdAndActiveTrue(Long id);

    Optional<ShippingMethod> findByDefaultMethodTrueAndActiveTrue();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT sm FROM ShippingMethod sm WHERE sm.id = :id")
    Optional<ShippingMethod> findByIdForUpdate(@Param("id") Long id);
}
