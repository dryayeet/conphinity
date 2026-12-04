package com.conphinity.bank.integration;

import com.conphinity.bank.dto.transaction.DepositWithdrawRequest;
import com.conphinity.bank.dto.transaction.TransactionResponse;
import com.conphinity.bank.dto.transaction.TransferRequest;
import com.conphinity.bank.dto.transaction.TransferResponse;
import com.conphinity.bank.model.entity.Account;
import com.conphinity.bank.model.entity.Customer;
import com.conphinity.bank.model.entity.User;
import com.conphinity.bank.model.enums.AccountType;
import com.conphinity.bank.model.enums.Role;
import com.conphinity.bank.repository.AccountRepository;
import com.conphinity.bank.repository.CustomerRepository;
import com.conphinity.bank.repository.TransactionRepository;
import com.conphinity.bank.repository.UserRepository;
import com.conphinity.bank.security.UserPrincipal;
import com.conphinity.bank.service.TransactionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class TransferConcurrencyIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired private TransactionService transactionService;
    @Autowired private TransactionRepository transactionRepository;
    @Autowired private AccountRepository accountRepository;
    @Autowired private CustomerRepository customerRepository;
    @Autowired private UserRepository userRepository;

    @Test
    void sameKeyRetriesPostExactlyOnce() throws Exception {
        Owner owner = newOwner("same-key");
        long accountId = owner.account().getAccountId();
        String key = UUID.randomUUID().toString();

        List<Callable<TransactionResponse>> attempts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            attempts.add(() -> transactionService.deposit(accountId, owner.principal(), key,
                    new DepositWithdrawRequest(new BigDecimal("100.00"), "concurrent retry")));
        }
        List<TransactionResponse> results = runAll(attempts);

        assertThat(results).extracting(TransactionResponse::transactionId)
                .containsOnly(results.get(0).transactionId());
        assertThat(accountRepository.findById(accountId).orElseThrow().getBalance())
                .isEqualByComparingTo("100.0000");
        assertThat(transactionRepository.countByAccount_AccountId(accountId)).isEqualTo(1L);
    }

    @Test
    void distinctDepositsSumExactly() throws Exception {
        Owner owner = newOwner("distinct-deposits");
        long accountId = owner.account().getAccountId();

        List<Callable<TransactionResponse>> attempts = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            String key = UUID.randomUUID().toString();
            attempts.add(() -> transactionService.deposit(accountId, owner.principal(), key,
                    new DepositWithdrawRequest(new BigDecimal("10.00"), null)));
        }
        runAll(attempts);

        assertThat(accountRepository.findById(accountId).orElseThrow().getBalance())
                .isEqualByComparingTo("200.0000");
    }

    @Test
    void oppositeDirectionTransfersDoNotDeadlockAndConserveMoney() throws Exception {
        Owner a = newOwner("transfer-a");
        Owner b = newOwner("transfer-b");
        fund(a, "1000.00");
        fund(b, "1000.00");
        long idA = a.account().getAccountId();
        long idB = b.account().getAccountId();
        String numberA = a.account().getAccountNumber();
        String numberB = b.account().getAccountNumber();

        List<Callable<TransferResponse>> attempts = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            boolean aToB = i % 2 == 0;
            String key = UUID.randomUUID().toString();
            attempts.add(() -> aToB
                    ? transactionService.transfer(a.principal(), key,
                            new TransferRequest(idA, numberB, new BigDecimal("5.00"), null))
                    : transactionService.transfer(b.principal(), key,
                            new TransferRequest(idB, numberA, new BigDecimal("5.00"), null)));
        }
        // runAll rethrows if any transfer fails, including a PostgreSQL deadlock abort.
        runAll(attempts);

        BigDecimal balanceA = accountRepository.findById(idA).orElseThrow().getBalance();
        BigDecimal balanceB = accountRepository.findById(idB).orElseThrow().getBalance();
        assertThat(balanceA.add(balanceB)).isEqualByComparingTo("2000.0000");
    }

    private record Owner(UserPrincipal principal, Account account) {
    }

    private Owner newOwner(String tag) {
        String email = tag + "-" + UUID.randomUUID() + "@test.local";
        User user = userRepository.save(new User(email, "unused-hash", Role.CUSTOMER));
        Customer customer = customerRepository.save(new Customer(user, "Test " + tag, email, pan()));
        Account account = accountRepository.save(
                new Account(accountNumber(), customer, AccountType.SAVINGS, new BigDecimal("4.00")));
        UserPrincipal principal = new UserPrincipal(user.getUserId(), customer.getCustomerId(),
                email, "unused-hash", Role.CUSTOMER, true);
        return new Owner(principal, account);
    }

    private void fund(Owner owner, String amount) {
        transactionService.deposit(owner.account().getAccountId(), owner.principal(),
                UUID.randomUUID().toString(), new DepositWithdrawRequest(new BigDecimal(amount), "seed"));
    }

    private static <T> List<T> runAll(List<Callable<T>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(Math.min(tasks.size(), 10));
        try {
            List<Future<T>> futures = pool.invokeAll(tasks, 60, TimeUnit.SECONDS);
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get());
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }
}
