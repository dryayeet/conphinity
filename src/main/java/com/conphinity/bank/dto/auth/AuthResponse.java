package com.conphinity.bank.dto.auth;

import com.conphinity.bank.model.enums.Role;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        Role role,
        Long customerId) {
}
