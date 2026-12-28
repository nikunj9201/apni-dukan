package com.apnidukan.apnidukan;

import com.apnidukan.apnidukan.notification.EmailDeliveryEvent;
import com.apnidukan.apnidukan.notification.EmailService;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class EmailServiceTests {
    @Test
    void deliversEmailUsingTemplate() {
        JavaMailSender sender = mock(JavaMailSender.class);
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        when(sender.createMimeMessage()).thenReturn(message);
        EmailService service = new EmailService(sender, "noreply@example.com");

        boolean delivered = service.deliver(new EmailDeliveryEvent("owner@example.com",
                "Low stock", "low-stock.html", "Shop Owner",
                "Product: Milk & stock: 2", "LOW_STOCK"));

        assertThat(delivered).isTrue();
        verify(sender).send(message);
    }

    @Test
    void reportsMailFailuresForNotificationHistory() {
        JavaMailSender sender = mock(JavaMailSender.class);
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        when(sender.createMimeMessage()).thenReturn(message);
        doThrow(new MailSendException("SMTP unavailable")).when(sender).send(message);
        EmailService service = new EmailService(sender, "noreply@example.com");

        boolean delivered = service.deliver(new EmailDeliveryEvent("owner@example.com",
                "Out of stock", "out-of-stock.html", "Shop Owner",
                "Product: Milk", "OUT_OF_STOCK"));

        assertThat(delivered).isFalse();
    }
}
