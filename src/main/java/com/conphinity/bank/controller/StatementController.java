package com.conphinity.bank.controller;

import com.conphinity.bank.dto.statement.StatementResponse;
import com.conphinity.bank.security.UserPrincipal;
import com.conphinity.bank.service.StatementService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/accounts/{accountId}")
public class StatementController {

    private final StatementService statementService;

    public StatementController(StatementService statementService) {
        this.statementService = statementService;
    }

    @GetMapping("/statement")
    @PreAuthorize("hasAnyRole('CUSTOMER','ADMIN')")
    public StatementResponse statement(@PathVariable Long accountId,
                                       @RequestParam(required = false) LocalDate fromDate,
                                       @RequestParam(required = false) LocalDate toDate,
                                       @RequestParam(defaultValue = "0") @Min(0) int page,
                                       @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
                                       @AuthenticationPrincipal UserPrincipal principal) {
        return statementService.statement(accountId, fromDate, toDate, page, size, principal);
    }
}
