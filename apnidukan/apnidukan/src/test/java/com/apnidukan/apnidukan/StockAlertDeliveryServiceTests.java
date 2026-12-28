package com.apnidukan.apnidukan;

import com.apnidukan.apnidukan.entity.EmailNotificationLog;
import com.apnidukan.apnidukan.entity.StockAlertLog;
import com.apnidukan.apnidukan.repository.EmailNotificationLogRepository;
import com.apnidukan.apnidukan.repository.StockAlertLogRepository;
import com.apnidukan.apnidukan.service.StockAlertDeliveryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StockAlertDeliveryServiceTests {
    @Mock private EmailNotificationLogRepository emailLogRepository;
    @Mock private StockAlertLogRepository stockAlertRepository;

    @Test
    void recordsSuccessfulEmailInBothNotificationLogs() {
        EmailNotificationLog email = new EmailNotificationLog();
        StockAlertLog alert = new StockAlertLog();
        when(emailLogRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(email));
        when(stockAlertRepository.findById(1L)).thenReturn(Optional.of(alert));
        StockAlertDeliveryService service = new StockAlertDeliveryService(
                emailLogRepository, stockAlertRepository);

        service.recordDelivery(1L, 2L, true);

        assertThat(email.getDeliveryStatus()).isEqualTo("SENT");
        assertThat(email.getSentAt()).isNotNull();
        assertThat(alert.isEmailSent()).isTrue();
        assertThat(alert.getSentAt()).isNotNull();
    }

    @Test
    void recordsFailedEmailWithoutMarkingAlertSent() {
        EmailNotificationLog email = new EmailNotificationLog();
        StockAlertLog alert = new StockAlertLog();
        when(emailLogRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(email));
        when(stockAlertRepository.findById(1L)).thenReturn(Optional.of(alert));
        StockAlertDeliveryService service = new StockAlertDeliveryService(
                emailLogRepository, stockAlertRepository);

        service.recordDelivery(1L, 2L, false);

        assertThat(email.getDeliveryStatus()).isEqualTo("FAILED");
        assertThat(email.getErrorMessage()).contains("delivery failure");
        assertThat(alert.isEmailSent()).isFalse();
    }
}
