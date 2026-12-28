package com.apnidukan.apnidukan.controller;

import com.apnidukan.apnidukan.service.CashfreeWebhookRouter;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments/webhooks/cashfree")
public class CashfreeWebhookController {
    private final CashfreeWebhookRouter webhookRouter;

    public CashfreeWebhookController(CashfreeWebhookRouter webhookRouter) {
        this.webhookRouter = webhookRouter;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.OK)
    public void receive(@RequestHeader("x-webhook-timestamp") String timestamp,
                        @RequestHeader("x-webhook-signature") String signature,
                        @RequestBody String rawBody) {
        webhookRouter.receive(timestamp, signature, rawBody);
    }
}
