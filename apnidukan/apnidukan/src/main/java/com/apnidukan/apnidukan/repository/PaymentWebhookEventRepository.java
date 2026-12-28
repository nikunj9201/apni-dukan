package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.PaymentWebhookEvent;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public class PaymentWebhookEventRepository {
    @PersistenceContext
    private EntityManager entityManager;

    @Transactional
    public boolean claimCashfreeEvent(String eventId, String eventType, Long paymentId) {
        int inserted = entityManager.createNativeQuery("""
                INSERT IGNORE INTO payment_webhook_events
                    (gateway, gateway_event_id, payment_id, event_type, processing_status, received_at)
                VALUES ('CASHFREE', :eventId, :paymentId, :eventType, 'RECEIVED', CURRENT_TIMESTAMP(6))
                """)
                .setParameter("eventId", eventId)
                .setParameter("paymentId", paymentId)
                .setParameter("eventType", eventType)
                .executeUpdate();
        return inserted == 1;
    }

    @Transactional
    public Optional<PaymentWebhookEvent> findCashfreeEvent(String eventId) {
        return entityManager.createQuery("""
                        select e from PaymentWebhookEvent e
                        where e.gateway = 'CASHFREE' and e.gatewayEventId = :eventId
                        """, PaymentWebhookEvent.class)
                .setParameter("eventId", eventId)
                .getResultStream().findFirst();
    }

    @Transactional
    public void markProcessed(String eventId, PaymentWebhookEvent event, String status, Long paymentId) {
        event.setProcessingStatus(status);
        event.setProcessedAt(LocalDateTime.now());
        if (paymentId != null) {
            event.setPayment(entityManager.getReference(
                    com.apnidukan.apnidukan.entity.Payment.class, paymentId));
        }
    }
}
