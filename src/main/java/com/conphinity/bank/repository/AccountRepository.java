package com.conphinity.bank.repository;

import com.conphinity.bank.model.entity.Account;
import com.conphinity.bank.model.enums.AccountStatus;
import com.conphinity.bank.model.enums.AccountType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long>, JpaSpecificationExecutor<Account> {

    /** Row lock for balance and status changes. Multi-account callers must lock in ascending accountId order. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Account a where a.accountId = :accountId")
    Optional<Account> findByIdForUpdate(@Param("accountId") Long accountId);

    boolean existsByAccountNumber(String accountNumber);

    /**
     * Id only. Loading the entity before locking it would leave a stale version in the session, and
     * the lock would then fail with an optimistic locking error when another transfer got in between.
     */
    @Query("select a.accountId from Account a where a.accountNumber = :accountNumber")
    Optional<Long> findIdByAccountNumber(@Param("accountNumber") String accountNumber);

    List<Account> findByCustomer_CustomerIdOrderByAccountIdAsc(Long customerId);

    @Query("select a.accountId from Account a where a.status = :status and a.accountType = :accountType order by a.accountId")
    List<Long> findIdsByStatusAndType(@Param("status") AccountStatus status,
                                      @Param("accountType") AccountType accountType);
}
