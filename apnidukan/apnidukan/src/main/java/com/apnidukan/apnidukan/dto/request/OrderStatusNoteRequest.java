package com.apnidukan.apnidukan.dto.request;

import jakarta.validation.constraints.Size;

public record OrderStatusNoteRequest(@Size(max = 1000) String note) {
}
