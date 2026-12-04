package com.conphinity.bank.service;

import com.conphinity.bank.dto.account.AccountResponse;
import com.conphinity.bank.dto.admin.AdminCustomerSummary;
import com.conphinity.bank.dto.customer.CustomerResponse;
import com.conphinity.bank.exception.ResourceNotFoundException;
import com.conphinity.bank.exception.UnauthorizedAccessException;
import com.conphinity.bank.model.entity.Customer;
import com.conphinity.bank.model.enums.Role;
import com.conphinity.bank.repository.AccountRepository;
import com.conphinity.bank.repository.CustomerRepository;
import com.conphinity.bank.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final AccountRepository accountRepository;
    private final AccountService accountService;

    public CustomerService(CustomerRepository customerRepository,
                           AccountRepository accountRepository,
                           AccountService accountService) {
        this.customerRepository = customerRepository;
        this.accountRepository = accountRepository;
        this.accountService = accountService;
    }

    /** IDOR check: a customer may read only their own profile. Admins may read any. */
    @Transactional(readOnly = true)
    public CustomerResponse getCustomer(Long customerId, UserPrincipal principal) {
        if (principal.getRole() == Role.CUSTOMER && !customerId.equals(principal.getCustomerId())) {
            throw new UnauthorizedAccessException("Access denied");
        }
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
        List<AccountResponse> accounts = accountRepository
                .findByCustomer_CustomerIdOrderByAccountIdAsc(customerId)
                .stream()
                .map(accountService::toResponse)
                .toList();
        return new CustomerResponse(
                customer.getCustomerId(),
                customer.getFullName(),
                customer.getEmail(),
                customer.getStatus(),
                accounts);
    }

    @Transactional(readOnly = true)
    public List<AdminCustomerSummary> listCustomers() {
        return customerRepository.findAllSummaries();
    }
}
