package com.apnidukan.apnidukan.scheduler;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class AuthRateLimitCleanupJob {
    private final JdbcTemplate jdbcTemplate;

    public AuthRateLimitCleanupJob(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Scheduled(cron = "0 15 3 * * *")
    public void removeExpiredBuckets() {
        jdbcTemplate.update("DELETE FROM auth_rate_limit_buckets WHERE window_start < CURRENT_TIMESTAMP - INTERVAL 1 DAY");
    }
}
