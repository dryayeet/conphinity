package com.conphinity.bank.model.entity;

import com.conphinity.bank.exception.InsufficientBalanceException;
import com.conphinity.bank.exception.InvalidAccountStateException;
import com.conphinity.bank.model.enums.AccountStatus;
import com.conphinity.bank.model.enums.AccountType;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "accounts")
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "account_id")
    private Long accountId;

    @Column(name = "account_number", nullable = false, unique = true, length = 20)
    private String accountNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 20)
    private AccountType accountType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AccountStatus status = AccountStatus.ACTIVE;

    /** Cached balance. The transactions ledger is the source of truth. */
    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal balance;

    @Column(name = "interest_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal interestRate;

    /** Optimistic lock. Pessimistic locking is layered on top in the service layer. */
    @Version
    @Column(nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Account() {
    }

    public Account(String accountNumber, Customer customer, AccountType accountType, BigDecimal interestRate) {
        this.accountNumber = accountNumber;
        this.customer = customer;
        this.accountType = accountType;
        this.interestRate = interestRate;
        this.balance = BigDecimal.ZERO.setScale(4);
        this.status = AccountStatus.ACTIVE;
    }

    public boolean isActive() {
        return status == AccountStatus.ACTIVE;
    }

    /** CLOSED is permitted only when the balance is exactly zero, and only once. */
    public boolean canClose() {
        return status != AccountStatus.CLOSED && balance.compareTo(BigDecimal.ZERO) == 0;
    }

    /** Callers must also post the matching ledger row in the same transaction. */
    public void credit(BigDecimal amount) {
        requireActive();
        balance = balance.add(amount).setScale(4);
    }

    public void debit(BigDecimal amount) {
        requireActive();
        if (balance.compareTo(amount) < 0) {
            throw new InsufficientBalanceException("Insufficient balance");
        }
        balance = balance.subtract(amount).setScale(4);
    }

    /**
     * Admin transitions: ACTIVE <-> FROZEN, and ACTIVE or FROZEN -> CLOSED (balance must be zero).
     * CLOSED is terminal. A no-op transition is rejected so that the audit trail stays meaningful.
     */
    public void changeStatus(AccountStatus target) {
        if (status == AccountStatus.CLOSED) {
            throw new InvalidAccountStateException("Closed accounts cannot be reopened");
        }
        if (target == status) {
            throw new InvalidAccountStateException("Account is already " + status);
        }
        if (target == AccountStatus.CLOSED && balance.compareTo(BigDecimal.ZERO) != 0) {
            throw new InvalidAccountStateException("Account balance must be zero before closing");
        }
        status = target;
    }

    private void requireActive() {
        if (status != AccountStatus.ACTIVE) {
            throw new InvalidAccountStateException("Account is " + status);
        }
    }

    public Long getAccountId() { return accountId; }
    public String getAccountNumber() { return accountNumber; }
    public Customer getCustomer() { return customer; }
    public AccountType getAccountType() { return accountType; }
    public AccountStatus getStatus() { return status; }
    public BigDecimal getBalance() { return balance; }
    public BigDecimal getInterestRate() { return interestRate; }
    public Long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
}
