package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.Shopkeeper;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ShopkeeperRepository extends JpaRepository<Shopkeeper, Long> {
    long countByIdIsNotNull();

    @EntityGraph(attributePaths = {"user", "user.roles"})
    Optional<Shopkeeper> findByUser_Id(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Shopkeeper s where s.user.id = :userId")
    Optional<Shopkeeper> findLockedByUserId(@Param("userId") Long userId);

}
