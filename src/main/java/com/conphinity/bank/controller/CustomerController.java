package com.conphinity.bank.controller;

import com.conphinity.bank.dto.customer.CustomerResponse;
import com.conphinity.bank.security.UserPrincipal;
import com.conphinity.bank.service.CustomerService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping("/{customerId}")
    @PreAuthorize("hasAnyRole('CUSTOMER','ADMIN')")
    public CustomerResponse get(@PathVariable Long customerId,
                                @AuthenticationPrincipal UserPrincipal principal) {
        return customerService.getCustomer(customerId, principal);
    }
}
