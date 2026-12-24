package com.conphinity.bank.service;

import com.conphinity.bank.config.BankTime;
import com.conphinity.bank.dto.report.InterestRunResponse;
import com.conphinity.bank.model.entity.Account;
import com.conphinity.bank.model.entity.Customer;
import com.conphinity.bank.model.entity.Transaction;
import com.conphinity.bank.model.entity.User;
import com.conphinity.bank.model.enums.AccountStatus;
import com.conphinity.bank.model.enums.AccountType;
import com.conphinity.bank.model.enums.Direction;
import com.conphinity.bank.model.enums.Role;
import com.conphinity.bank.model.enums.TransactionType;
import com.conphinity.bank.repository.AccountRepository;
import com.conphinity.bank.repository.TransactionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InterestServiceTest {

    private static final Instant NOV_END = Instant.parse("2025-11-30T18:30:00Z"); // midnight IST

    @Mock private AccountRepository accountRepository;
    @Mock private TransactionRepository transactionRepository;
    @Mock private AuditLogService auditLogService;

    private InterestService service;

    @BeforeEach
    void setUp() {
        TransactionTemplate template = new TransactionTemplate(mock(PlatformTransactionManager.class));
        service = new InterestService(accountRepository, transactionRepository, template,
                auditLogService, new ObjectMapper());
    }

    @Test
    void roundingIsHalfEvenNotHalfUp() {
        // 0.04 * 1.50 / 1200 = 0.00005, which HALF_EVEN takes down to 0.0000.
        assertThat(InterestService.calculate(new BigDecimal("0.0400"), new BigDecimal("1.50")))
                .isEqualByComparingTo("0.0000");
        // 0.12 * 1.50 / 1200 = 0.00015, which HALF_EVEN takes up to 0.0002 because the preceding digit is odd.
        assertThat(InterestService.calculate(new BigDecimal("0.1200"), new BigDecimal("1.50")))
                .isEqualByComparingTo("0.0002");
    }

    @Test
    void monthlyInterestIsBalanceTimesAnnualRateOverTwelve() {
        assertThat(InterestService.calculate(new BigDecimal("1000.0000"), new BigDecimal("4.00")))
                .isEqualByComparingTo("3.3333");
    }

    @Test
    void eligibleAccountIsCreditedOnceAndTheRunIsAudited() {
        Account account = savings(1L, "1000.0000");
        YearMonth month = YearMonth.of(2025, 11);
        when(accountRepository.findIdsByStatusAndType(AccountStatus.ACTIVE, AccountType.SAVINGS)).thenReturn(List.of(1L));
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));
        when(transactionRepository.findByIdempotencyKey("INT_2025_11_ACC_1")).thenReturn(Optional.empty());
        when(transactionRepository.balanceBefore(1L, NOV_END, Direction.CREDIT, Direction.DEBIT))
                .thenReturn(new BigDecimal("1000.0000"));
        when(transactionRepository.saveAndFlush(any(Transaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        InterestRunResponse result = service.runForMonth(month, 5L, "10.0.0.1");

        assertThat(result.accountsProcessed()).isEqualTo(1);
        assertThat(result.skippedAlreadyProcessed()).isZero();
        assertThat(result.totalInterestCredited()).isEqualByComparingTo("3.3333");
        verify(auditLogService).record(eq(5L), eq(AuditLogService.INTEREST_JOB_RUN), eq("INTEREST_RUN"),
                anyString(), eq("10.0.0.1"), anyString());
    }

    @Test
    void monthAlreadyProcessedIsSkippedNotCreditedAgain() {
        Account account = savings(1L, "1000.0000");
        Transaction existing = new Transaction(java.util.UUID.randomUUID(), "INT_2025_11_ACC_1", account, null,
                TransactionType.INTEREST_CREDIT, Direction.CREDIT, new BigDecimal("3.3333"), "Interest");
        when(accountRepository.findIdsByStatusAndType(AccountStatus.ACTIVE, AccountType.SAVINGS)).thenReturn(List.of(1L));
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));
        when(transactionRepository.findByIdempotencyKey("INT_2025_11_ACC_1")).thenReturn(Optional.of(existing));

        InterestRunResponse result = service.runForMonth(YearMonth.of(2025, 11), null, null);

        assertThat(result.accountsProcessed()).isZero();
        assertThat(result.skippedAlreadyProcessed()).isEqualTo(1);
        verify(transactionRepository, never()).saveAndFlush(any(Transaction.class));
    }

    @Test
    void zeroBalanceAccountIsNotEligible() {
        Account account = savings(1L, "0.0000");
        when(accountRepository.findIdsByStatusAndType(AccountStatus.ACTIVE, AccountType.SAVINGS)).thenReturn(List.of(1L));
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));
        when(transactionRepository.balanceBefore(1L, NOV_END, Direction.CREDIT, Direction.DEBIT))
                .thenReturn(BigDecimal.ZERO);

        InterestRunResponse result = service.runForMonth(YearMonth.of(2025, 11), null, null);

        assertThat(result.accountsProcessed()).isZero();
        assertThat(result.skippedAlreadyProcessed()).isZero();
        verify(transactionRepository, never()).saveAndFlush(any(Transaction.class));
    }

    @Test
    void interestUsesTheMonthEndBalanceNotTodaysBalance() {
        Account account = savings(1L, "9000.0000");
        when(accountRepository.findIdsByStatusAndType(AccountStatus.ACTIVE, AccountType.SAVINGS)).thenReturn(List.of(1L));
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));
        when(transactionRepository.balanceBefore(1L, NOV_END, Direction.CREDIT, Direction.DEBIT))
                .thenReturn(new BigDecimal("1000.0000"));

        InterestRunResponse result = service.runForMonth(YearMonth.of(2025, 11), null, null);

        assertThat(result.totalInterestCredited()).isEqualByComparingTo("3.3333");
    }

    @Test
    void oneFailingAccountIsCountedAndTheRestStillRun() {
        Account account = savings(2L, "1000.0000");
        when(accountRepository.findIdsByStatusAndType(AccountStatus.ACTIVE, AccountType.SAVINGS)).thenReturn(List.of(1L, 2L));
        when(accountRepository.findByIdForUpdate(1L)).thenThrow(new IllegalStateException("broken"));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(account));
        when(transactionRepository.balanceBefore(2L, NOV_END, Direction.CREDIT, Direction.DEBIT))
                .thenReturn(new BigDecimal("1000.0000"));

        InterestRunResponse result = service.runForMonth(YearMonth.of(2025, 11), null, null);

        assertThat(result.accountsFailed()).isEqualTo(1);
        assertThat(result.accountsProcessed()).isEqualTo(1);
    }

    @Test
    void monthThatHasNotEndedIsRejected() {
        assertThatThrownBy(() -> service.runForMonth(YearMonth.now(BankTime.ZONE), null, null))
                .isInstanceOf(ResponseStatusException.class);
    }

    private static Account savings(long id, String balance) {
        User user = new User("interest-" + id + "@test.local", "hash", Role.CUSTOMER);
        Customer customer = new Customer(user, "Interest Test", "interest-" + id + "@test.local", "ABCDE1234F");
        Account account = new Account("900000000001", customer, AccountType.SAVINGS, new BigDecimal("4.00"));
        ReflectionTestUtils.setField(account, "accountId", id);
        account.credit(new BigDecimal(balance));
        return account;
    }
}
