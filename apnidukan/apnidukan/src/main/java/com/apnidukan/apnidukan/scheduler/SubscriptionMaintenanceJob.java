package com.apnidukan.apnidukan.scheduler;

import com.apnidukan.apnidukan.service.SubscriptionService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class SubscriptionMaintenanceJob {
    private final SubscriptionService subscriptionService;

    public SubscriptionMaintenanceJob(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @Scheduled(cron = "${subscriptions.expiry-cron:0 10 2 * * *}")
    public void expireSubscriptions() {
        subscriptionService.expireSubscriptions();
    }

    @Scheduled(cron = "${subscriptions.reminder-cron:0 20 9 * * *}")
    public void sendExpiryReminders() {
        subscriptionService.sendExpiryReminders();
    }
}
