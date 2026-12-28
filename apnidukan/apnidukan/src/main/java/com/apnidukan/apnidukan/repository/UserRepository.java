package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    boolean existsByEmail(String email);

    boolean existsByMobileNumber(String mobileNumber);

    @EntityGraph(attributePaths = "roles")
    Optional<User> findByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<User> findLockedByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findLockedById(@Param("id") Long id);

    @EntityGraph(attributePaths = "roles")
    @Query("select u from User u where u.id = :id")
    Optional<User> findWithRolesById(@Param("id") Long id);

    @EntityGraph(attributePaths = "roles")
    Page<User> findAllByRoles_RoleNameOrderByCreatedAtDesc(String roleName, Pageable pageable);

    @EntityGraph(attributePaths = "roles")
    Page<User> findAllByRoles_RoleNameAndAccountStatusOrderByCreatedAtDesc(
            String roleName, String accountStatus, Pageable pageable);
}
