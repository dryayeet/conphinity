package com.conphinity.bank.service;

import com.conphinity.bank.config.BankTime;
import com.conphinity.bank.dto.statement.StatementEntryDto;
import com.conphinity.bank.dto.statement.StatementResponse;
import com.conphinity.bank.exception.ResourceNotFoundException;
import com.conphinity.bank.model.entity.Account;
import com.conphinity.bank.model.enums.Direction;
import com.conphinity.bank.model.enums.TransactionType;
import com.conphinity.bank.repository.AccountRepository;
import com.conphinity.bank.security.UserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/**
 * Statement with a running balance. Entries are ordered by transaction_id, not created_at.
 * Every write to an account happens under that account's row lock, and the sequence value
 * is taken during the insert, so transaction_id order matches commit order for each account.
 * created_at comes from the application clock, which can skew across nodes.
 * The window function runs over the account's full
 * ledger first, and the date filter and paging apply afterwards. A filtered view
 * therefore still shows the true balance after each entry, not a balance that restarts
 * at the start of the date range.
 */
@Service
public class StatementService {

    private static final String ENTRIES_SQL = """
            WITH ledger AS (
                SELECT t.transaction_id,
                       t.reference_id,
                       t.created_at,
                       t.transaction_type,
                       t.direction,
                       t.amount,
                       t.narration,
                       SUM(CASE WHEN t.direction = 'CREDIT' THEN t.amount ELSE -t.amount END)
                           OVER (PARTITION BY t.account_id
                                 ORDER BY t.transaction_id ASC) AS running_balance
                FROM transactions t
                WHERE t.account_id = :accountId
            )
            SELECT transaction_id, reference_id, created_at, transaction_type, direction,
                   amount, narration, running_balance
            FROM ledger
            WHERE (CAST(:fromTs AS TIMESTAMPTZ) IS NULL OR created_at >= CAST(:fromTs AS TIMESTAMPTZ))
              AND (CAST(:toTs AS TIMESTAMPTZ) IS NULL OR created_at < CAST(:toTs AS TIMESTAMPTZ))
            ORDER BY transaction_id ASC
            LIMIT :limit OFFSET :offset
            """;

    private static final String COUNT_SQL = """
            SELECT COUNT(*)
            FROM transactions t
            WHERE t.account_id = :accountId
              AND (CAST(:fromTs AS TIMESTAMPTZ) IS NULL OR t.created_at >= CAST(:fromTs AS TIMESTAMPTZ))
              AND (CAST(:toTs AS TIMESTAMPTZ) IS NULL OR t.created_at < CAST(:toTs AS TIMESTAMPTZ))
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final AccountRepository accountRepository;
    private final AccountService accountService;

    public StatementService(NamedParameterJdbcTemplate jdbc,
                            AccountRepository accountRepository,
                            AccountService accountService) {
        this.jdbc = jdbc;
        this.accountRepository = accountRepository;
        this.accountService = accountService;
    }

    @Transactional(readOnly = true)
    public StatementResponse statement(Long accountId, LocalDate fromDate, LocalDate toDate,
                                       int page, int size, UserPrincipal principal) {
        if (fromDate != null && toDate != null && toDate.isBefore(fromDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "toDate must not be before fromDate");
        }
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
        accountService.validateOwnership(account, principal);

        // Date filters are inclusive, in Asia/Kolkata. toDate is converted to an exclusive upper bound.
        Instant from = fromDate == null ? null : fromDate.atStartOfDay(BankTime.ZONE).toInstant();
        Instant toExclusive = toDate == null ? null : toDate.plusDays(1).atStartOfDay(BankTime.ZONE).toInstant();

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("accountId", accountId)
                .addValue("fromTs", utc(from), Types.TIMESTAMP_WITH_TIMEZONE)
                .addValue("toTs", utc(toExclusive), Types.TIMESTAMP_WITH_TIMEZONE)
                .addValue("limit", size)
                .addValue("offset", (long) page * size);

        List<StatementEntryDto> entries = jdbc.query(ENTRIES_SQL, params, (rs, rowNum) -> mapRow(rs));
        Long total = jdbc.queryForObject(COUNT_SQL, params, Long.class);

        return new StatementResponse(
                account.getAccountId(),
                account.getAccountNumber(),
                account.getBalance(),
                page,
                size,
                total == null ? 0L : total,
                entries,
                BankTime.ZONE.getId());
    }

    /** The PostgreSQL driver accepts OffsetDateTime for TIMESTAMP_WITH_TIMEZONE, but not java.sql.Timestamp. */
    private static OffsetDateTime utc(Instant instant) {
        return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
    }

    private StatementEntryDto mapRow(ResultSet rs) throws SQLException {
        return new StatementEntryDto(
                rs.getLong("transaction_id"),
                rs.getObject("reference_id", UUID.class),
                rs.getTimestamp("created_at").toInstant(),
                TransactionType.valueOf(rs.getString("transaction_type")),
                Direction.valueOf(rs.getString("direction")),
                rs.getBigDecimal("amount"),
                rs.getBigDecimal("running_balance"),
                rs.getString("narration"));
    }
}
