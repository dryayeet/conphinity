package com.conphinity.bank.dto.account;

import com.conphinity.bank.model.enums.AccountType;
import jakarta.validation.constraints.NotNull;

/** customerId is ignored for CUSTOMER callers and required for ADMIN callers. */
public record OpenAccountRequest(
        @NotNull AccountType accountType,
        Long customerId) {
}
