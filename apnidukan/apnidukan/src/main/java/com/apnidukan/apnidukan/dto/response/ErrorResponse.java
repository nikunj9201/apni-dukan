package com.apnidukan.apnidukan.dto.response;

import java.time.Instant;
import java.util.Map;

public record ErrorResponse(int status, String code, String message, Instant timestamp, Map<String, String> errors) {
}
