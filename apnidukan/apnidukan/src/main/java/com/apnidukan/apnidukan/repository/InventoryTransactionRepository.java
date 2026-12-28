package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.InventoryTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryTransactionRepository extends JpaRepository<InventoryTransaction, Long> {
    Page<InventoryTransaction> findAllByProduct_IdOrderByCreatedAtDescIdDesc(Long productId, Pageable pageable);
}
