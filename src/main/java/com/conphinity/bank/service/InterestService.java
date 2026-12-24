package com.conphinity.bank.service;

import com.conphinity.bank.config.BankTime;
import com.conphinity.bank.dto.report.InterestRunResponse;
import com.conphinity.bank.model.entity.Account;
import com.conphinity.bank.model.entity.Transaction;
import com.conphinity.bank.model.enums.AccountStatus;
import com.conphinity.bank.model.enums.AccountType;
import com.conphinity.bank.model.enums.Direction;
import com.conphinity.bank.model.enums.TransactionType;
import com.conphinity.bank.repository.AccountRepository;
import com.conphinity.bank.repository.TransactionRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Simple monthly interest on ACTIVE SAVINGS accounts: month-end balance * annual% / 12, rounded
 * HALF_EVEN. The balance comes from the ledger as it stood when the billing month ended, so a late
 * run pays the same as a run on time, and an account opened later earns nothing for that month.
 * Each account is credited in its own transaction, under its row lock, with the key
 * INT_YYYY_MM_ACC_<id>. The month is a calendar month in Asia/Kolkata. A rerun, a manual run,
 * or a second node therefore cannot credit the same account twice for the same month.
 */
@Service
public class InterestService {

    private static final Logger log = LoggerFactory.getLogger(InterestService.class);
    private static final BigDecimal TWELVE_HUNDRED = new BigDecimal("1200");

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionTemplate transactionTemplate;
    private final AuditLogService auditLogService;
    private final ObjectMapper objectMapper;

    public InterestService(AccountRepository accountRepository,
                           TransactionRepository transactionRepository,
                           TransactionTemplate transactionTemplate,
                           AuditLogService auditLogService,
                           ObjectMapper objectMapper) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.transactionTemplate = transactionTemplate;
        this.auditLogService = auditLogService;
        this.objectMapper = objectMapper;
    }

    /** balance * annualRatePercent / 12 / 100, rounded to 4 places with HALF_EVEN. */
    public static BigDecimal calculate(BigDecimal balance, BigDecimal annualRatePercent) {
        return balance.multiply(annualRatePercent).divide(TWELVE_HUNDRED, 4, RoundingMode.HALF_EVEN);
    }

    public static String interestKey(YearMonth month, Long accountId) {
        return String.format("INT_%d_%02d_ACC_%d", month.getYear(), month.getMonthValue(), accountId);
    }

    /**
     * Not transactional as a whole. Each account commits on its own, so one bad account cannot undo
     * the rest of the run. The audit row is written at the end and records the summary.
     */
    public InterestRunResponse runForMonth(YearMonth billingMonth, Long actorUserId, String ipAddress) {
        if (!billingMonth.isBefore(YearMonth.now(BankTime.ZONE))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "billingMonth must be a month that has ended");
        }
        String runId = UUID.randomUUID().toString();
        List<Long> accountIds = accountRepository.findIdsByStatusAndType(AccountStatus.ACTIVE, AccountType.SAVINGS);

        int credited = 0;
        int alreadyProcessed = 0;
        int failed = 0;
        BigDecimal total = BigDecimal.ZERO.setScale(4);
        for (Long accountId : accountIds) {
            Outcome outcome;
            try {
                outcome = transactionTemplate.execute(status -> creditOne(accountId, billingMonth));
            } catch (RuntimeException ex) {
                log.error("Interest run {}: account {} failed for {}", runId, accountId, billingMonth, ex);
                failed++;
                continue;
            }
            switch (outcome.kind()) {
                case CREDITED -> {
                    credited++;
                    total = total.add(outcome.amount());
                }
                case ALREADY_PROCESSED -> alreadyProcessed++;
                case NOT_ELIGIBLE -> {
                    // Frozen, closed, zero balance, or zero interest. Nothing to record.
                }
            }
        }

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("runId", runId);
        details.put("billingMonth", billingMonth.toString());
        details.put("accountsProcessed", credited);
        details.put("skippedAlreadyProcessed", alreadyProcessed);
        details.put("accountsFailed", failed);
        details.put("totalInterestCredited", total.toPlainString());
        auditLogService.record(actorUserId, AuditLogService.INTEREST_JOB_RUN, "INTEREST_RUN", runId,
                ipAddress, toJson(details));

        return new InterestRunResponse(runId, billingMonth.toString(), credited, total, alreadyProcessed, failed);
    }

    private Outcome creditOne(Long accountId, YearMonth month) {
        Optional<Account> locked = accountRepository.findByIdForUpdate(accountId);
        if (locked.isEmpty()) {
            return Outcome.notEligible();
        }
        Account account = locked.get();
        if (!account.isActive() || account.getAccountType() != AccountType.SAVINGS) {
            return Outcome.notEligible();
        }

        String key = interestKey(month, accountId);
        if (transactionRepository.findByIdempotencyKey(key).isPresent()) {
            return Outcome.alreadyProcessed();
        }

        Instant monthEnd = month.plusMonths(1).atDay(1).atStartOfDay(BankTime.ZONE).toInstant();
        BigDecimal balance = transactionRepository.balanceBefore(
                accountId, monthEnd, Direction.CREDIT, Direction.DEBIT);
        BigDecimal interest = calculate(balance, account.getInterestRate());
        if (interest.signum() <= 0) {
            return Outcome.notEligible();
        }

        account.credit(interest);
        transactionRepository.saveAndFlush(new Transaction(
                UUID.randomUUID(), key, account, null,
                TransactionType.INTEREST_CREDIT, Direction.CREDIT, interest, "Interest " + month));
        return Outcome.credited(interest);
    }

    private String toJson(Map<String, Object> values) {
        try {
            return objectMapper.writeValueAsString(values);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not serialize interest run details", ex);
        }
    }

    private record Outcome(Kind kind, BigDecimal amount) {
        enum Kind { CREDITED, ALREADY_PROCESSED, NOT_ELIGIBLE }

        static Outcome credited(BigDecimal amount) { return new Outcome(Kind.CREDITED, amount); }
        static Outcome alreadyProcessed() { return new Outcome(Kind.ALREADY_PROCESSED, BigDecimal.ZERO); }
        static Outcome notEligible() { return new Outcome(Kind.NOT_ELIGIBLE, BigDecimal.ZERO); }
    }
}
