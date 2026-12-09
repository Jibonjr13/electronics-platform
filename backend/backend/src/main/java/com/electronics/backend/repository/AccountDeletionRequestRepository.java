package com.electronics.backend.repository;

import com.electronics.backend.entity.AccountDeletionRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface AccountDeletionRequestRepository extends JpaRepository<AccountDeletionRequest, Long> {
    boolean existsByUser_IdAndStatus(Long userId, String status);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from AccountDeletionRequest r join fetch r.user where r.id=:id")
    Optional<AccountDeletionRequest> findByIdForUpdate(@Param("id") Long id);
    @Query("select r from AccountDeletionRequest r join fetch r.user where r.status=:status order by r.requestedAt asc")
    List<AccountDeletionRequest> findAllWithUserByStatus(@Param("status") String status);
}
