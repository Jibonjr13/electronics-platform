package com.electronics.backend.repository;

import com.electronics.backend.entity.AccountOtpChallenge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;


public interface AccountOtpChallengeRepository extends JpaRepository<AccountOtpChallenge, Long> {
    void deleteAllByUser_Id(Long userId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from AccountOtpChallenge c where c.user.id=:userId and c.channel=:channel and c.consumedAt is null order by c.createdAt desc")
    java.util.List<AccountOtpChallenge> findPendingForUpdate(@Param("userId") Long userId, @Param("channel") String channel);
}
