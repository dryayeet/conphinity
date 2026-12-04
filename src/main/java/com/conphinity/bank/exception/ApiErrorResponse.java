package com.conphinity.bank.exception;

import java.time.Instant;
import java.util.Map;

/** Client-safe error body. Never contains stack traces, SQL, or internal identifiers. */
public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        Map<String, String> fieldErrors) {

    public static ApiErrorResponse of(int status, String error, String message) {
        return new ApiErrorResponse(Instant.now(), status, error, message, Map.of());
    }
}
