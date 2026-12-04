package com.conphinity.bank.model.entity;

import com.conphinity.bank.model.enums.Direction;
import com.conphinity.bank.model.enums.TransactionType;
import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Append-only ledger row. @Immutable makes Hibernate refuse updates, and the
 * entity has no setters. The DB role also has UPDATE/DELETE revoked (V2).
 */
@Entity
@Immutable
@Table(name = "transactions")
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "transaction_id")
    private Long transactionId;

    @Column(name = "reference_id", nullable = false)
    private UUID referenceId;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 100)
    private String idempotencyKey;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "counterparty_account_id")
    private Account counterpartyAccount;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 25)
    private TransactionType transactionType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Direction direction;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(length = 255)
    private String narration;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Transaction() {
    }

    public Transaction(UUID referenceId, String idempotencyKey, Account account, Account counterpartyAccount,
                       TransactionType transactionType, Direction direction, BigDecimal amount, String narration) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Transaction amount must be greater than zero");
        }
        this.referenceId = referenceId;
        this.idempotencyKey = idempotencyKey;
        this.account = account;
        this.counterpartyAccount = counterpartyAccount;
        this.transactionType = transactionType;
        this.direction = direction;
        this.amount = amount.setScale(4);
        this.narration = narration;
    }

    public Long getTransactionId() { return transactionId; }
    public UUID getReferenceId() { return referenceId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public Account getAccount() { return account; }
    public Account getCounterpartyAccount() { return counterpartyAccount; }
    public TransactionType getTransactionType() { return transactionType; }
    public Direction getDirection() { return direction; }
    public BigDecimal getAmount() { return amount; }
    public String getNarration() { return narration; }
    public Instant getCreatedAt() { return createdAt; }
}
