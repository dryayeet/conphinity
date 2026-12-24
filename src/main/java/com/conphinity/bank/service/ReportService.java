package com.conphinity.bank.service;

import com.conphinity.bank.dto.report.MonthlyInterestReportDto;
import com.conphinity.bank.dto.report.TopAccountVolumeDto;
import com.conphinity.bank.model.enums.AccountType;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Types;
import java.time.YearMonth;
import java.util.List;

/**
 * Admin reports. Native parameterised SQL. Interest is reported under the month it was earned,
 * taken from the ledger key INT_YYYY_MM_ACC_<id>, not the month the credit was posted.
 */
@Service
public class ReportService {

    private static final String MONTHLY_INTEREST_SQL = """
            SELECT REPLACE(SUBSTRING(t.idempotency_key FROM 5 FOR 7), '_', '-') AS interest_month,
                   a.account_number,
                   c.full_name AS customer_name,
                   a.interest_rate,
                   SUM(t.amount) AS total_interest,
                   COUNT(*) AS credit_events
            FROM transactions t
            JOIN accounts a ON a.account_id = t.account_id
            JOIN customers c ON c.customer_id = a.customer_id
            WHERE t.transaction_type = 'INTEREST_CREDIT'
              AND (CAST(:month AS TEXT) IS NULL
                   OR REPLACE(SUBSTRING(t.idempotency_key FROM 5 FOR 7), '_', '-') = CAST(:month AS TEXT))
            GROUP BY 1, 2, 3, 4
            ORDER BY 1, 2
            """;

    private static final String TOP_ACCOUNTS_SQL = """
            SELECT ranked.volume_rank, ranked.account_id, ranked.account_number, ranked.customer_name,
                   ranked.account_type, ranked.transaction_count, ranked.total_volume
            FROM (
                SELECT a.account_id,
                       a.account_number,
                       c.full_name AS customer_name,
                       a.account_type,
                       COUNT(t.transaction_id) AS transaction_count,
                       SUM(t.amount) AS total_volume,
                       DENSE_RANK() OVER (ORDER BY SUM(t.amount) DESC) AS volume_rank
                FROM transactions t
                JOIN accounts a ON a.account_id = t.account_id
                JOIN customers c ON c.customer_id = a.customer_id
                GROUP BY a.account_id, a.account_number, c.full_name, a.account_type
            ) ranked
            WHERE ranked.volume_rank <= :limit
            ORDER BY ranked.volume_rank, ranked.account_number
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public ReportService(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** month == null returns every month that has interest credits. */
    @Transactional(readOnly = true)
    public List<MonthlyInterestReportDto> monthlyInterest(YearMonth month) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("month", month == null ? null : month.toString(), Types.VARCHAR);
        return jdbc.query(MONTHLY_INTEREST_SQL, params, (rs, rowNum) -> new MonthlyInterestReportDto(
                rs.getString("interest_month"),
                rs.getString("account_number"),
                rs.getString("customer_name"),
                rs.getBigDecimal("interest_rate"),
                rs.getBigDecimal("total_interest"),
                rs.getLong("credit_events")));
    }

    @Transactional(readOnly = true)
    public List<TopAccountVolumeDto> topAccounts(int limit) {
        return jdbc.query(TOP_ACCOUNTS_SQL, new MapSqlParameterSource("limit", limit), (rs, rowNum) -> new TopAccountVolumeDto(
                rs.getLong("volume_rank"),
                rs.getLong("account_id"),
                rs.getString("account_number"),
                rs.getString("customer_name"),
                AccountType.valueOf(rs.getString("account_type")),
                rs.getLong("transaction_count"),
                rs.getBigDecimal("total_volume")));
    }
}
