package com.conphinity.bank.dto.auth;

import com.conphinity.bank.model.enums.Role;

import java.time.Instant;

public record RegisterResponse(
        Long userId,
        Long customerId,
        String fullName,
        String email,
        Role role,
        Instant createdAt) {
}
