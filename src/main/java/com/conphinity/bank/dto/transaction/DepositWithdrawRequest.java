package com.conphinity.bank.dto.transaction;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Matches NUMERIC(19,4): at most 15 integer digits and 4 fraction digits. */
public record DepositWithdrawRequest(
        @NotNull @Positive @Digits(integer = 15, fraction = 4) BigDecimal amount,
        @Size(max = 255) String narration) {
}
