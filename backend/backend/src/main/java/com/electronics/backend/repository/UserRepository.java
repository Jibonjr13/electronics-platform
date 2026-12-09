
package com.electronics.backend.repository;

import com.electronics.backend.entity.User;
import com.electronics.backend.enums.AccountStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    Optional<User> findByUsernameIgnoreCase(String username);

    boolean existsByEmail(String email);

    boolean existsByUsernameIgnoreCase(String username);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT u
        FROM User u
        WHERE u.email = :email
        """)
    Optional<User> findByEmailForUpdate(
            @Param("email") String email
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT u
        FROM User u
        WHERE u.id = :id
        """)
    Optional<User> findByIdForUpdate(
            @Param("id") Long id
    );

    @Query("""
        SELECT COUNT(DISTINCT u.id)
        FROM User u
        JOIN u.roles r
        WHERE r.name = :roleName
        """)
    long countUsersByRoleName(
            @Param("roleName") String roleName
    );

    @Query("""
        SELECT COUNT(DISTINCT u.id)
        FROM User u
        JOIN u.roles r
        WHERE r.name = :roleName
        AND u.accountStatus = :status
        """)
    long countUsersByRoleNameAndStatus(
            @Param("roleName") String roleName,
            @Param("status") AccountStatus status
    );

    @Query("""
        SELECT DISTINCT u
        FROM User u
        LEFT JOIN FETCH u.roles
        WHERE u.email = :email
        """)
    Optional<User> findByEmailWithRoles(
            @Param("email") String email
    );

    @Query(
        value = """
            SELECT DISTINCT u
            FROM User u
            LEFT JOIN u.roles r
            WHERE
                (
                    :keyword IS NULL
                    OR LOWER(u.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                    OR LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%'))
                )
                AND (:status IS NULL OR u.accountStatus = :status)
                AND (:roleName IS NULL OR r.name = :roleName)
            """,
        countQuery = """
            SELECT COUNT(DISTINCT u.id)
            FROM User u
            LEFT JOIN u.roles r
            WHERE
                (
                    :keyword IS NULL
                    OR LOWER(u.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                    OR LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%'))
                )
                AND (:status IS NULL OR u.accountStatus = :status)
                AND (:roleName IS NULL OR r.name = :roleName)
            """
    )
    Page<User> searchAdminUsers(
            @Param("keyword") String keyword,
            @Param("status") AccountStatus status,
            @Param("roleName") String roleName,
            Pageable pageable
    );


    @Query("""
        SELECT DISTINCT u
        FROM User u
        LEFT JOIN FETCH u.roles
        WHERE u.id IN :ids
        """)
    List<User> findAllWithRolesByIdIn(
            @Param("ids") Collection<Long> ids
    );

    List<User> findAllByRoles_NameAndAccountStatus(String roleName, AccountStatus accountStatus);

    @Query("""
        SELECT DISTINCT u
        FROM User u
        LEFT JOIN FETCH u.roles
        WHERE u.id = :id
        """)
    Optional<User> findByIdWithRoles(
        @Param("id") Long id
    );
}
