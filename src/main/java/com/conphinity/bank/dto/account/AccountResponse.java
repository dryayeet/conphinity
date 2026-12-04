package com.conphinity.bank.dto.account;

import com.conphinity.bank.model.enums.AccountStatus;
import com.conphinity.bank.model.enums.AccountType;

import java.math.BigDecimal;
import java.time.Instant;

public record AccountResponse(
        Long accountId,
        String accountNumber,
        Long customerId,
        AccountType accountType,
        AccountStatus status,
        BigDecimal balance,
        BigDecimal interestRate,
        Instant createdAt) {
}
