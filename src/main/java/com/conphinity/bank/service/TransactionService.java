package com.conphinity.bank.service;

import com.conphinity.bank.dto.transaction.DepositWithdrawRequest;
import com.conphinity.bank.dto.transaction.TransactionResponse;
import com.conphinity.bank.dto.transaction.TransferRequest;
import com.conphinity.bank.dto.transaction.TransferResponse;
import com.conphinity.bank.exception.DuplicateResourceException;
import com.conphinity.bank.exception.ResourceNotFoundException;
import com.conphinity.bank.model.entity.Account;
import com.conphinity.bank.model.entity.Transaction;
import com.conphinity.bank.model.enums.Direction;
import com.conphinity.bank.model.enums.TransactionType;
import com.conphinity.bank.repository.AccountRepository;
import com.conphinity.bank.repository.TransactionRepository;
import com.conphinity.bank.security.UserPrincipal;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

/**
 * Deposits, withdrawals, and transfers. Each runs in one transaction. Accounts are locked with
 * SELECT ... FOR UPDATE before the idempotency replay check, so a same-key retry waits for the
 * first attempt to commit and then sees its rows.
 *
 * Lock order: any operation that touches two accounts locks them in ascending account_id order,
 * whatever the direction. The destination's account number is resolved before any lock is taken.
 */
@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final AccountService accountService;

    public TransactionService(TransactionRepository transactionRepository,
                              AccountRepository accountRepository,
                              AccountService accountService) {
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
        this.accountService = accountService;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TransactionResponse deposit(Long accountId, UserPrincipal principal,
                                       String idempotencyKey, DepositWithdrawRequest request) {
        return move(accountId, principal, idempotencyKey, request, TransactionType.DEPOSIT);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TransactionResponse withdraw(Long accountId, UserPrincipal principal,
                                        String idempotencyKey, DepositWithdrawRequest request) {
        return move(accountId, principal, idempotencyKey, request, TransactionType.WITHDRAWAL);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TransferResponse transfer(UserPrincipal principal, String idempotencyKey, TransferRequest request) {
        Account destinationLookup = accountRepository.findByAccountNumber(request.destinationAccountNumber())
                .orElseThrow(() -> new ResourceNotFoundException("Destination account not found"));
        Long sourceId = request.sourceAccountId();
        Long destinationId = destinationLookup.getAccountId();
        if (sourceId.equals(destinationId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Source and destination accounts must differ");
        }

        boolean sourceIsLower = sourceId < destinationId;
        Account lower = lockAccount(Math.min(sourceId, destinationId));
        Account higher = lockAccount(Math.max(sourceId, destinationId));
        Account source = sourceIsLower ? lower : higher;
        Account destination = sourceIsLower ? higher : lower;

        accountService.validateOwnership(source, principal);

        BigDecimal amount = request.amount().setScale(4);
        String base = scopeKey(principal, idempotencyKey);
        String outKey = base + "_OUT";
        String inKey = base + "_IN";

        Optional<Transaction> previous = transactionRepository.findByIdempotencyKey(outKey);
        if (previous.isPresent()) {
            return replayTransfer(previous.get(), source, destination, amount);
        }

        // Each call checks ACTIVE status and balance on its own account.
        source.debit(amount);
        destination.credit(amount);

        UUID referenceId = UUID.randomUUID();
        try {
            Transaction out = transactionRepository.saveAndFlush(new Transaction(
                    referenceId, outKey, source, destination,
                    TransactionType.TRANSFER_OUT, Direction.DEBIT, amount, request.narration()));
            transactionRepository.saveAndFlush(new Transaction(
                    referenceId, inKey, destination, source,
                    TransactionType.TRANSFER_IN, Direction.CREDIT, amount, request.narration()));

            return new TransferResponse(
                    referenceId,
                    source.getAccountId(),
                    destination.getAccountNumber(),
                    amount,
                    source.getBalance(),
                    "COMPLETED",
                    out.getCreatedAt());
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("Idempotency-Key is already in use");
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    protected TransactionResponse move(Long accountId, UserPrincipal principal, String idempotencyKey,
                                       DepositWithdrawRequest request, TransactionType type) {
        Account account = lockAccount(accountId);
        accountService.validateOwnership(account, principal);

        BigDecimal amount = request.amount().setScale(4);
        String scopedKey = scopeKey(principal, idempotencyKey);

        Optional<Transaction> previous = transactionRepository.findByIdempotencyKey(scopedKey);
        if (previous.isPresent()) {
            return replayMove(previous.get(), accountId, type, amount);
        }

        Direction direction;
        if (type == TransactionType.DEPOSIT) {
            account.credit(amount);
            direction = Direction.CREDIT;
        } else {
            account.debit(amount);
            direction = Direction.DEBIT;
        }

        try {
            Transaction tx = transactionRepository.saveAndFlush(new Transaction(
                    UUID.randomUUID(), scopedKey, account, null, type, direction, amount, request.narration()));
            return toResponse(tx, account.getBalance());
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("Idempotency-Key is already in use");
        }
    }

    private Account lockAccount(Long accountId) {
        return accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
    }

    private TransactionResponse replayMove(Transaction original, Long accountId, TransactionType type, BigDecimal amount) {
        boolean sameRequest = original.getAccount().getAccountId().equals(accountId)
                && original.getTransactionType() == type
                && original.getAmount().compareTo(amount) == 0;
        if (!sameRequest) {
            throw new DuplicateResourceException("Idempotency-Key was already used for a different request");
        }
        BigDecimal balanceAfter = transactionRepository.balanceAfter(
                accountId, original.getTransactionId(), Direction.CREDIT, Direction.DEBIT);
        return toResponse(original, balanceAfter);
    }

    private TransferResponse replayTransfer(Transaction out, Account source, Account destination, BigDecimal amount) {
        boolean sameRequest = out.getTransactionType() == TransactionType.TRANSFER_OUT
                && out.getAccount().getAccountId().equals(source.getAccountId())
                && out.getCounterpartyAccount() != null
                && out.getCounterpartyAccount().getAccountId().equals(destination.getAccountId())
                && out.getAmount().compareTo(amount) == 0;
        if (!sameRequest) {
            throw new DuplicateResourceException("Idempotency-Key was already used for a different request");
        }
        BigDecimal sourceBalance = transactionRepository.balanceAfter(
                source.getAccountId(), out.getTransactionId(), Direction.CREDIT, Direction.DEBIT);
        return new TransferResponse(
                out.getReferenceId(),
                source.getAccountId(),
                destination.getAccountNumber(),
                amount,
                sourceBalance,
                "COMPLETED",
                out.getCreatedAt());
    }

    /** Scoped per user, so one customer cannot probe whether another customer's key exists. */
    private String scopeKey(UserPrincipal principal, String idempotencyKey) {
        return principal.getUserId() + ":" + idempotencyKey;
    }

    private TransactionResponse toResponse(Transaction tx, BigDecimal resultingBalance) {
        return new TransactionResponse(
                tx.getTransactionId(),
                tx.getReferenceId(),
                tx.getAccount().getAccountId(),
                tx.getTransactionType(),
                tx.getDirection(),
                tx.getAmount(),
                resultingBalance,
                tx.getCreatedAt());
    }
}
