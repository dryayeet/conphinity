package com.conphinity.bank.dto.transaction;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * The destination is given by its 12-digit account number. The server resolves it to an
 * account_id and locks by account_id, in ascending order, so account numbers never reach the lock.
 */
public record TransferRequest(
        @NotNull Long sourceAccountId,
        @NotBlank @Pattern(regexp = "^\\d{12}$", message = "destinationAccountNumber must be 12 digits")
        String destinationAccountNumber,
        @NotNull @Positive @Digits(integer = 15, fraction = 4) BigDecimal amount,
        @Size(max = 255) String narration) {
}
