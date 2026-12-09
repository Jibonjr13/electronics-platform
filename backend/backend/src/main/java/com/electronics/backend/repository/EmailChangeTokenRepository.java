package com.electronics.backend.repository;
import com.electronics.backend.entity.EmailChangeToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
public interface EmailChangeTokenRepository extends JpaRepository<EmailChangeToken, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from EmailChangeToken t where t.tokenHash=:hash")
    Optional<EmailChangeToken> findByTokenHashForUpdate(@Param("hash") String hash);

    void deleteAllByUser_Id(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from EmailChangeToken t where t.user.id=:userId and t.pendingEmail=:email and t.usedAt is null order by t.createdAt desc, t.id desc")
    java.util.List<EmailChangeToken> findPendingForUpdate(@Param("userId") Long userId, @Param("email") String email);
}
