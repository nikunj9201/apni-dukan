package com.apnidukan.apnidukan.dto.response;

import com.apnidukan.apnidukan.enums.DayOfWeek;

import java.time.LocalTime;

public record OperatingHoursResponse(
        DayOfWeek day,
        boolean isOpen,
        LocalTime openingTime,
        LocalTime closingTime) {
}
