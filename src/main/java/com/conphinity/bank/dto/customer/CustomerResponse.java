package com.conphinity.bank.dto.customer;

import com.conphinity.bank.dto.account.AccountResponse;
import com.conphinity.bank.model.enums.CustomerStatus;

import java.util.List;

/** PAN is deliberately omitted. It is not needed on screen and is sensitive. */
public record CustomerResponse(
        Long customerId,
        String fullName,
        String email,
        CustomerStatus status,
        List<AccountResponse> accounts) {
}
