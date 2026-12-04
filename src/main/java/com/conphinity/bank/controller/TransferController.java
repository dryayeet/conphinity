package com.conphinity.bank.controller;

import com.conphinity.bank.dto.transaction.TransferRequest;
import com.conphinity.bank.dto.transaction.TransferResponse;
import com.conphinity.bank.security.UserPrincipal;
import com.conphinity.bank.service.IdempotencyService;
import com.conphinity.bank.service.TransactionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/transfers")
public class TransferController {

    private final TransactionService transactionService;

    public TransferController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CUSTOMER')")
    public TransferResponse transfer(@RequestHeader("Idempotency-Key")
                                     @NotBlank @Pattern(regexp = IdempotencyService.KEY_PATTERN) String idempotencyKey,
                                     @Valid @RequestBody TransferRequest request,
                                     @AuthenticationPrincipal UserPrincipal principal) {
        return transactionService.transfer(principal, idempotencyKey, request);
    }
}
