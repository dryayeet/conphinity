package com.conphinity.bank.dto.transaction;

import com.conphinity.bank.model.enums.Direction;
import com.conphinity.bank.model.enums.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransactionResponse(
        Long transactionId,
        UUID referenceId,
        Long accountId,
        TransactionType transactionType,
        Direction direction,
        BigDecimal amount,
        BigDecimal resultingBalance,
        Instant createdAt) {
}
