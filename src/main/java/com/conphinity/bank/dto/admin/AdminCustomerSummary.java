package com.conphinity.bank.dto.admin;

import com.conphinity.bank.model.enums.CustomerStatus;

public record AdminCustomerSummary(
        Long customerId,
        String fullName,
        String email,
        CustomerStatus status,
        Long accountCount) {
}
