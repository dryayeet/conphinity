package com.conphinity.bank.repository;

import com.conphinity.bank.model.entity.Transaction;
import com.conphinity.bank.model.enums.Direction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    Optional<Transaction> findByIdempotencyKey(String idempotencyKey);

    long countByAccount_AccountId(Long accountId);

    /** Balance of one account from the ledger, counting only rows posted before the cutoff. */
    @Query("""
            select coalesce(sum(case when t.direction = :credit then t.amount else 0 end), 0)
                 - coalesce(sum(case when t.direction = :debit then t.amount else 0 end), 0)
            from Transaction t
            where t.account.accountId = :accountId and t.createdAt < :cutoff
            """)
    BigDecimal balanceBefore(@Param("accountId") Long accountId,
                             @Param("cutoff") Instant cutoff,
                             @Param("credit") Direction credit,
                             @Param("debit") Direction debit);

    /**
     * Balance of one account as of a given ledger row, computed from the ledger.
     * Used to answer an idempotent replay without reporting today's balance.
     */
    @Query("""
            select coalesce(sum(case when t.direction = :credit then t.amount else 0 end), 0)
                 - coalesce(sum(case when t.direction = :debit then t.amount else 0 end), 0)
            from Transaction t
            where t.account.accountId = :accountId and t.transactionId <= :upTo
            """)
    BigDecimal balanceAfter(@Param("accountId") Long accountId,
                            @Param("upTo") Long upTo,
                            @Param("credit") Direction credit,
                            @Param("debit") Direction debit);
}
