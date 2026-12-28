package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.SubscriptionWebhookEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SubscriptionWebhookEventRepository extends JpaRepository<SubscriptionWebhookEvent, Long> {
    Optional<SubscriptionWebhookEvent> findByGatewayEventId(String gatewayEventId);

    @Modifying
    @Query(value = "INSERT IGNORE INTO subscription_webhook_events "
            + "(gateway_event_id, event_type, processing_status) VALUES (:eventId, :eventType, 'RECEIVED')",
            nativeQuery = true)
    int claim(@Param("eventId") String eventId, @Param("eventType") String eventType);

    @Modifying
    @Query(value = "UPDATE subscription_webhook_events SET subscription_payment_id = :paymentId, "
            + "processing_status = :status, processed_at = CURRENT_TIMESTAMP(6) WHERE gateway_event_id = :eventId",
            nativeQuery = true)
    int markProcessed(@Param("eventId") String eventId, @Param("paymentId") Long paymentId,
                      @Param("status") String status);
}
