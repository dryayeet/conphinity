package com.conphinity.bank.controller;

import com.conphinity.bank.dto.transaction.DepositWithdrawRequest;
import com.conphinity.bank.dto.transaction.TransactionResponse;
import com.conphinity.bank.security.UserPrincipal;
import com.conphinity.bank.service.TransactionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/accounts/{accountId}")
public class TransactionController {

    /** Letters, digits, and hyphens, 8 to 64 characters. Covers UUIDs and keeps the scoped key under 100. */
    private static final String KEY_PATTERN = "^[A-Za-z0-9-]{8,64}$";

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping("/deposits")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CUSTOMER')")
    public TransactionResponse deposit(@PathVariable Long accountId,
                                       @RequestHeader("Idempotency-Key") @NotBlank @Pattern(regexp = KEY_PATTERN) String idempotencyKey,
                                       @Valid @RequestBody DepositWithdrawRequest request,
                                       @AuthenticationPrincipal UserPrincipal principal) {
        return transactionService.deposit(accountId, principal, idempotencyKey, request);
    }

    @PostMapping("/withdrawals")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CUSTOMER')")
    public TransactionResponse withdraw(@PathVariable Long accountId,
                                        @RequestHeader("Idempotency-Key") @NotBlank @Pattern(regexp = KEY_PATTERN) String idempotencyKey,
                                        @Valid @RequestBody DepositWithdrawRequest request,
                                        @AuthenticationPrincipal UserPrincipal principal) {
        return transactionService.withdraw(accountId, principal, idempotencyKey, request);
    }
}
