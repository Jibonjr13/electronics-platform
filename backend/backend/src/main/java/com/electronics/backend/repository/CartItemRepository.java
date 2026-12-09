
package com.electronics.backend.repository;

import com.electronics.backend.entity.CartItem;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CartItemRepository
        extends JpaRepository<CartItem, Long> {

    List<CartItem> findAllByCart_Id(Long cartId);

    Optional<CartItem> findByCart_IdAndProduct_Id(
        Long cartId,
        Long productId
    );

    void deleteByCart_IdAndProduct_Id(
        Long cartId,
        Long productId
    );

    void deleteAllByCart_Id(Long cartId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT ci
        FROM CartItem ci
        WHERE ci.cart.id = :cartId
        ORDER BY ci.product.id ASC
    """)
    List<CartItem> findAllByCartIdForUpdate(
        @Param("cartId") Long cartId
    );
}
