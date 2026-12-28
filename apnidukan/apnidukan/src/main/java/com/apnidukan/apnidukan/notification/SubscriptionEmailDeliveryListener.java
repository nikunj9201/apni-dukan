package com.apnidukan.apnidukan.notification;

import com.apnidukan.apnidukan.service.OrderEmailLogService;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class SubscriptionEmailDeliveryListener {
    private final EmailService emailService;
    private final OrderEmailLogService logService;

    public SubscriptionEmailDeliveryListener(EmailService emailService, OrderEmailLogService logService) {
        this.emailService = emailService;
        this.logService = logService;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void sendAfterCommit(SubscriptionEmailEvent event) {
        boolean delivered = emailService.deliver(new EmailDeliveryEvent(event.recipient(), event.subject(),
                "subscription-event.html", event.displayName(), event.messageValue(), event.notificationType()));
        logService.recordDelivery(event.emailNotificationId(), delivered);
    }
}
