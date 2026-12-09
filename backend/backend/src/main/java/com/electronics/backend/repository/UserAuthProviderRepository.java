package com.electronics.backend.repository;

import com.electronics.backend.entity.UserAuthProvider;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserAuthProviderRepository
        extends JpaRepository<UserAuthProvider, Long> {

    Optional<UserAuthProvider> findByProviderAndProviderSubject(
            String provider,
            String providerSubject
    );

    java.util.List<UserAuthProvider> findAllByUser_Id(Long userId);

    void deleteAllByUser_Id(Long userId);

    Optional<UserAuthProvider> findByUser_IdAndProvider(
            Long userId,
            String provider
    );


        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("""
                SELECT p
                FROM UserAuthProvider p
                WHERE p.provider = :provider
                AND p.providerSubject = :subject
                """)
        Optional<UserAuthProvider> findByProviderAndProviderSubjectForUpdate(
                @Param("provider") String provider,
                @Param("subject") String subject
        );

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("""
                SELECT p
                FROM UserAuthProvider p
                WHERE p.user.id = :userId
                AND p.provider = :provider
                """)
        Optional<UserAuthProvider> findByUserIdAndProviderForUpdate(
                @Param("userId") Long userId,
                @Param("provider") String provider
        );
}