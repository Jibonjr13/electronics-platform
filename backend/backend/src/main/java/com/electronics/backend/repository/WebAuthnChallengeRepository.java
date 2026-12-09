package com.electronics.backend.repository;
import com.electronics.backend.entity.WebAuthnChallenge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.Optional;
public interface WebAuthnChallengeRepository extends JpaRepository<WebAuthnChallenge,Long> {
 void deleteAllByUser_Id(Long userId);
 @Lock(LockModeType.PESSIMISTIC_WRITE)
 java.util.List<WebAuthnChallenge> findAllByUser_IdAndPurposeAndConsumedAtIsNull(Long userId,String purpose);
 @Lock(LockModeType.PESSIMISTIC_WRITE)
 Optional<WebAuthnChallenge> findFirstByUser_IdAndPurposeAndConsumedAtIsNullOrderByCreatedAtDescIdDesc(Long userId,String purpose);
}
