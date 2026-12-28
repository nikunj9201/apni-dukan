package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.StockAlertLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockAlertLogRepository extends JpaRepository<StockAlertLog, Long> {
    boolean existsByEventKey(String eventKey);
}
