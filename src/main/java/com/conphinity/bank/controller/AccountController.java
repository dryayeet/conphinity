package com.conphinity.bank.controller;

import com.conphinity.bank.dto.account.AccountResponse;
import com.conphinity.bank.dto.account.OpenAccountRequest;
import com.conphinity.bank.security.UserPrincipal;
import com.conphinity.bank.service.AccountService;
import com.conphinity.bank.service.IdempotencyService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    /** Idempotent: a retry with the same key returns the original account with 201. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CUSTOMER','ADMIN')")
    public AccountResponse open(@RequestHeader("Idempotency-Key")
                                @NotBlank @Pattern(regexp = IdempotencyService.KEY_PATTERN) String idempotencyKey,
                                @Valid @RequestBody OpenAccountRequest request,
                                @AuthenticationPrincipal UserPrincipal principal) {
        return accountService.open(request, principal, idempotencyKey);
    }

    @GetMapping("/{accountId}")
    @PreAuthorize("hasAnyRole('CUSTOMER','ADMIN')")
    public AccountResponse get(@PathVariable Long accountId,
                               @AuthenticationPrincipal UserPrincipal principal) {
        return accountService.getAccount(accountId, principal);
    }
}
