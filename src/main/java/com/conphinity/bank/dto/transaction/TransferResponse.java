package com.conphinity.bank.dto.transaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** destinationBalance is omitted on purpose, so the sender cannot see the counterparty's balance. */
public record TransferResponse(
        UUID referenceId,
        Long sourceAccountId,
        String destinationAccountNumber,
        BigDecimal amount,
        BigDecimal sourceBalance,
        String status,
        Instant createdAt) {
}
