package com.conphinity.bank.security;

import com.conphinity.bank.integration.AbstractPostgresIntegrationTest;
import com.conphinity.bank.model.entity.Account;
import com.conphinity.bank.model.entity.Customer;
import com.conphinity.bank.model.entity.User;
import com.conphinity.bank.model.enums.AccountType;
import com.conphinity.bank.model.enums.Role;
import com.conphinity.bank.repository.AccountRepository;
import com.conphinity.bank.repository.CustomerRepository;
import com.conphinity.bank.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Server-side RBAC and IDOR checks, through the real security filter chain with real Bearer tokens. */
@SpringBootTest
@AutoConfigureMockMvc
class RbacAndIdorSecurityTest extends AbstractPostgresIntegrationTest {

    @Autowired private MockMvc mvc;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository userRepository;
    @Autowired private CustomerRepository customerRepository;
    @Autowired private AccountRepository accountRepository;

    private record Party(Long customerId, Account account, String token) {
    }

    @Test
    void customerCannotReadAnotherCustomersAccount() throws Exception {
        Party a = customer();
        Party b = customer();
        mvc.perform(get("/api/v1/accounts/{id}", b.account().getAccountId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(a.token())))
                .andExpect(status().isForbidden());
    }

    @Test
    void customerCannotDepositIntoAnotherCustomersAccount() throws Exception {
        Party a = customer();
        Party b = customer();
        mvc.perform(post("/api/v1/accounts/{id}/deposits", b.account().getAccountId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(a.token()))
                        .header("Idempotency-Key", "idor-deposit-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":\"10.00\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void customerCannotReadAnotherCustomersStatement() throws Exception {
        Party a = customer();
        Party b = customer();
        mvc.perform(get("/api/v1/accounts/{id}/statement", b.account().getAccountId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(a.token())))
                .andExpect(status().isForbidden());
    }

    @Test
    void customerCannotReadAnotherCustomersProfile() throws Exception {
        Party a = customer();
        Party b = customer();
        mvc.perform(get("/api/v1/customers/{id}", b.customerId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(a.token())))
                .andExpect(status().isForbidden());
    }

    @Test
    void customerCannotCallAdminOrReportEndpoints() throws Exception {
        Party a = customer();
        mvc.perform(get("/api/v1/admin/customers").header(HttpHeaders.AUTHORIZATION, bearer(a.token())))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/reports/top-accounts").header(HttpHeaders.AUTHORIZATION, bearer(a.token())))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanReadAnyStatement() throws Exception {
        Party a = customer();
        String adminToken = adminToken();
        mvc.perform(get("/api/v1/accounts/{id}/statement", a.account().getAccountId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk());
    }

    @Test
    void requestWithoutTokenIsUnauthorised() throws Exception {
        Party a = customer();
        mvc.perform(get("/api/v1/accounts/{id}", a.account().getAccountId()))
                .andExpect(status().isUnauthorized());
    }

    private Party customer() {
        String email = "rbac-" + UUID.randomUUID() + "@test.local";
        User user = userRepository.save(new User(email, "unused-hash", Role.CUSTOMER));
        Customer customer = customerRepository.save(new Customer(user, "Rbac Party", email, pan()));
        Account account = accountRepository.save(
                new Account(accountNumber(), customer, AccountType.SAVINGS, new BigDecimal("4.00")));
        UserPrincipal principal = new UserPrincipal(user.getUserId(), customer.getCustomerId(),
                email, "unused-hash", Role.CUSTOMER, true);
        return new Party(customer.getCustomerId(), account, jwtService.generateAccessToken(principal));
    }

    private String adminToken() {
        String email = "admin-" + UUID.randomUUID() + "@test.local";
        User admin = userRepository.save(new User(email, "unused-hash", Role.ADMIN));
        UserPrincipal principal = new UserPrincipal(admin.getUserId(), null, email, "unused-hash", Role.ADMIN, true);
        return jwtService.generateAccessToken(principal);
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
