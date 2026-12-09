package com.electronics.backend.repository;
import com.electronics.backend.entity.WebAuthnCredential;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface WebAuthnCredentialRepository extends JpaRepository<WebAuthnCredential,Long> {
 void deleteAllByUser_Id(Long userId);
 List<WebAuthnCredential> findAllByUser_IdOrderByCreatedAtDesc(Long userId);
 Optional<WebAuthnCredential> findByUser_IdAndCredentialId(Long userId,String credentialId);
 Optional<WebAuthnCredential> findByIdAndUser_Id(Long id,Long userId);
 long countByUser_Id(Long userId);
 void deleteByIdAndUser_Id(Long id,Long userId);
}
