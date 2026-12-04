package com.conphinity.bank.dto.statement;

import com.conphinity.bank.model.enums.Direction;
import com.conphinity.bank.model.enums.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record StatementEntryDto(
        Long transactionId,
        UUID referenceId,
        Instant createdAt,
        TransactionType transactionType,
        Direction direction,
        BigDecimal amount,
        BigDecimal runningBalance,
        String narration) {
}
