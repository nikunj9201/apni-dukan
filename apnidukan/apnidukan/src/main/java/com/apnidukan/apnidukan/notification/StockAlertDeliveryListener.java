package com.apnidukan.apnidukan.notification;

import com.apnidukan.apnidukan.service.StockAlertDeliveryService;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class StockAlertDeliveryListener {
    private final EmailService emailService;
    private final StockAlertDeliveryService deliveryService;

    public StockAlertDeliveryListener(EmailService emailService, StockAlertDeliveryService deliveryService) {
        this.emailService = emailService;
        this.deliveryService = deliveryService;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void sendAfterCommit(StockAlertEmailEvent event) {
        EmailDeliveryEvent emailEvent = new EmailDeliveryEvent(event.recipient(), event.subject(),
                event.templateName(), event.displayName(), event.messageValue(), event.notificationType());
        boolean delivered = emailService.deliver(emailEvent);
        deliveryService.recordDelivery(event.stockAlertId(), event.emailNotificationId(), delivered);
    }
}
