package com.conphinity.bank.integration;

import com.conphinity.bank.config.BankTime;
import com.conphinity.bank.dto.report.MonthlyInterestReportDto;
import com.conphinity.bank.model.entity.Account;
import com.conphinity.bank.model.entity.Customer;
import com.conphinity.bank.model.entity.User;
import com.conphinity.bank.model.enums.AccountType;
import com.conphinity.bank.model.enums.Role;
import com.conphinity.bank.repository.AccountRepository;
import com.conphinity.bank.repository.CustomerRepository;
import com.conphinity.bank.repository.UserRepository;
import com.conphinity.bank.security.UserPrincipal;
import com.conphinity.bank.service.InterestService;
import com.conphinity.bank.service.ReportService;
import com.conphinity.bank.service.StatementService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Date-filtered SQL and interest months, against real PostgreSQL. */
class InterestAndStatementIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired private InterestService interestService;
    @Autowired private ReportService reportService;
    @Autowired private StatementService statementService;
    @Autowired private UserRepository userRepository;
    @Autowired private CustomerRepository customerRepository;
    @Autowired private AccountRepository accountRepository;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void interestIsPaidOnTheMonthEndBalanceAndReportedUnderThatMonth() {
        YearMonth billed = YearMonth.now(BankTime.ZONE).minusMonths(2);
        Account account = account();
        deposit(account, "1000.0000", billed.atDay(10));
        deposit(account, "5000.0000", billed.plusMonths(1).atDay(1)); // after the month ended

        interestService.runForMonth(billed, null, null);

        assertThat(reportService.monthlyInterest(billed))
                .filteredOn(row -> row.accountNumber().equals(account.getAccountNumber()))
                .extracting(MonthlyInterestReportDto::totalInterestCredited)
                .containsExactly(new BigDecimal("3.3333"));
    }

    @Test
    void accountOpenedLaterEarnsNothingForAnEarlierMonth() {
        Account account = account();
        deposit(account, "1000.0000", LocalDate.now(BankTime.ZONE));

        interestService.runForMonth(YearMonth.now(BankTime.ZONE).minusMonths(3), null, null);

        assertThat(reportService.monthlyInterest(null))
                .noneMatch(row -> row.accountNumber().equals(account.getAccountNumber()));
    }

    @Test
    void statementDateFilterIsInclusiveInIst() {
        Account account = account();
        LocalDate day = LocalDate.of(2025, 11, 10);
        deposit(account, "1.0000", day.minusDays(1));
        deposit(account, "2.0000", day);
        deposit(account, "4.0000", day.plusDays(1));
        UserPrincipal admin = new UserPrincipal(0L, null, "admin@test.local", "x", Role.ADMIN, true);

        var entries = statementService.statement(account.getAccountId(), day, day, 0, 20, admin).entries();

        assertThat(entries).hasSize(1);
        assertThat(entries.get(0).runningBalance()).isEqualByComparingTo("3.0000");
    }

    private Account account() {
        String email = "interest-" + UUID.randomUUID() + "@test.local";
        User user = userRepository.save(new User(email, "unused-hash", Role.CUSTOMER));
        Customer customer = customerRepository.save(new Customer(user, "Interest Party", email, pan()));
        return accountRepository.save(
                new Account(accountNumber(), customer, AccountType.SAVINGS, new BigDecimal("4.00")));
    }

    /** A backdated deposit, posted just after midnight IST on the given day. */
    private void deposit(Account account, String amount, LocalDate day) {
        OffsetDateTime at = ZonedDateTime.of(day.atTime(0, 1), BankTime.ZONE).toOffsetDateTime();
        jdbc.update("insert into transactions(reference_id, idempotency_key, account_id, transaction_type, "
                        + "direction, amount, created_at) values (?, ?, ?, 'DEPOSIT', 'CREDIT', ?, ?)",
                UUID.randomUUID(), "it-" + UUID.randomUUID(), account.getAccountId(), new BigDecimal(amount), at);
        jdbc.update("update accounts set balance = balance + ? where account_id = ?",
                new BigDecimal(amount), account.getAccountId());
    }
}
