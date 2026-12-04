package com.conphinity.bank.dto.account;

import com.conphinity.bank.model.enums.AccountStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateAccountStatusRequest(
        @NotNull AccountStatus status,
        @Size(max = 255) String reason) {
}
