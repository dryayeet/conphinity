package com.conphinity.bank.controller;

import com.conphinity.bank.config.BankTime;
import com.conphinity.bank.dto.account.AccountResponse;
import com.conphinity.bank.dto.account.UpdateAccountStatusRequest;
import com.conphinity.bank.dto.admin.AdminAccountView;
import com.conphinity.bank.dto.admin.AdminCustomerSummary;
import com.conphinity.bank.dto.report.InterestRunRequest;
import com.conphinity.bank.dto.report.InterestRunResponse;
import com.conphinity.bank.model.enums.AccountStatus;
import com.conphinity.bank.model.enums.AccountType;
import com.conphinity.bank.security.UserPrincipal;
import com.conphinity.bank.service.AccountService;
import com.conphinity.bank.service.CustomerService;
import com.conphinity.bank.service.InterestService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AccountService accountService;
    private final CustomerService customerService;
    private final InterestService interestService;

    public AdminController(AccountService accountService, CustomerService customerService,
                           InterestService interestService) {
        this.accountService = accountService;
        this.customerService = customerService;
        this.interestService = interestService;
    }

    @GetMapping("/customers")
    public List<AdminCustomerSummary> customers() {
        return customerService.listCustomers();
    }

    @GetMapping("/accounts")
    public List<AdminAccountView> accounts(@RequestParam(required = false) AccountStatus status,
                                           @RequestParam(required = false) AccountType accountType) {
        return accountService.listAccounts(status, accountType);
    }

    /** Freeze, unfreeze, or close. Closing needs a zero balance. A closed account cannot be reopened. */
    @PatchMapping("/accounts/{accountId}/status")
    public AccountResponse changeStatus(@PathVariable Long accountId,
                                        @Valid @RequestBody UpdateAccountStatusRequest request,
                                        @AuthenticationPrincipal UserPrincipal principal,
                                        HttpServletRequest http) {
        return accountService.changeStatus(accountId, request.status(), request.reason(),
                principal, http.getRemoteAddr());
    }

    /** Manual trigger for the monthly interest run. Safe to repeat for the same month. */
    @PostMapping("/jobs/monthly-interest")
    public InterestRunResponse runMonthlyInterest(@Valid @RequestBody(required = false) InterestRunRequest request,
                                                  @AuthenticationPrincipal UserPrincipal principal,
                                                  HttpServletRequest http) {
        YearMonth month = request == null || request.billingMonth() == null
                ? YearMonth.now(BankTime.ZONE).minusMonths(1)
                : YearMonth.parse(request.billingMonth());
        return interestService.runForMonth(month, principal.getUserId(), http.getRemoteAddr());
    }
}
