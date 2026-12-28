package com.apnidukan.apnidukan.notification;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Service
public class EmailService {
    private static final Logger logger = LoggerFactory.getLogger(EmailService.class);
    private final JavaMailSender mailSender;
    private final String senderAddress;

    public EmailService(JavaMailSender mailSender, @Value("${spring.mail.username:}") String senderAddress) {
        this.mailSender = mailSender;
        this.senderAddress = senderAddress;
    }

    public boolean deliver(EmailDeliveryEvent event) {
        try {
            Resource template = new ClassPathResource("templates/email/" + event.templateName());
            String html;
            try (var input = template.getInputStream()) {
                html = StreamUtils.copyToString(input, StandardCharsets.UTF_8)
                        .replace("{{name}}", escapeHtml(event.displayName()))
                        .replace("{{value}}", escapeHtml(event.messageValue()));
            }
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, StandardCharsets.UTF_8.name());
            if (!senderAddress.isBlank()) {
                helper.setFrom(senderAddress);
            }
            helper.setTo(event.recipient());
            helper.setSubject(event.subject());
            helper.setText(html, true);
            mailSender.send(message);
            return true;
        } catch (MailException | MessagingException | IOException exception) {
            logger.error("Email delivery failed for notification type {} ({})",
                    event.notificationType(), exception.getClass().getSimpleName());
            return false;
        }
    }

    private String escapeHtml(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
