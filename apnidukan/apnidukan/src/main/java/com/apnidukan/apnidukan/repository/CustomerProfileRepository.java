package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.CustomerProfile;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CustomerProfileRepository extends JpaRepository<CustomerProfile, Long> {
    long countByIdIsNotNull();

    @EntityGraph(attributePaths = {"user", "user.roles"})
    Optional<CustomerProfile> findByUser_Id(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from CustomerProfile p where p.user.id = :userId")
    Optional<CustomerProfile> findLockedByUserId(@Param("userId") Long userId);
}
