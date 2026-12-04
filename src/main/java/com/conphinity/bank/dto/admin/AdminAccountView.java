package com.conphinity.bank.dto.admin;

import com.conphinity.bank.model.enums.AccountStatus;
import com.conphinity.bank.model.enums.AccountType;

import java.math.BigDecimal;
import java.time.Instant;

public record AdminAccountView(
        Long accountId,
        String accountNumber,
        Long customerId,
        String customerName,
        AccountType accountType,
        AccountStatus status,
        BigDecimal balance,
        BigDecimal interestRate,
        Instant createdAt) {
}
