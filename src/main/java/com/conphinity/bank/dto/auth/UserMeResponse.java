package com.conphinity.bank.dto.auth;

import com.conphinity.bank.model.enums.Role;

public record UserMeResponse(
        Long userId,
        String email,
        Role role,
        Long customerId) {
}
