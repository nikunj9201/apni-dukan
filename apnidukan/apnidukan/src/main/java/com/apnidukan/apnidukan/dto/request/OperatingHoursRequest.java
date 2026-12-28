package com.apnidukan.apnidukan.dto.request;

import com.apnidukan.apnidukan.enums.DayOfWeek;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;

public record OperatingHoursRequest(
        @NotNull DayOfWeek day,
        boolean isOpen,
        LocalTime openingTime,
        LocalTime closingTime) {

    @AssertTrue(message = "Open days require opening and closing times; overnight hours are not supported")
    public boolean isScheduleValid() {
        if (!isOpen) {
            return openingTime == null && closingTime == null;
        }
        return openingTime != null && closingTime != null && openingTime.isBefore(closingTime);
    }
}
