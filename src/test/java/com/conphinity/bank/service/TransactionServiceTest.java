package com.conphinity.bank.service;

import com.conphinity.bank.dto.transaction.DepositWithdrawRequest;
import com.conphinity.bank.dto.transaction.TransferRequest;
import com.conphinity.bank.dto.transaction.TransferResponse;
import com.conphinity.bank.exception.DuplicateResourceException;
import com.conphinity.bank.exception.InsufficientBalanceException;
import com.conphinity.bank.exception.InvalidAccountStateException;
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
import com.conphinity.bank.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock private TransactionRepository transactionRepository;
    @Mock private AccountRepository accountRepository;
    @Mock private AccountService accountService;

    private TransactionService service;
    private UserPrincipal principal;
    private Account source;
    private Account destination;

    @BeforeEach
    void setUp() {
        service = new TransactionService(transactionRepository, accountRepository, accountService);
        principal = new UserPrincipal(42L, 7L, "owner@test.local", "hash", Role.CUSTOMER, true);
        source = account(1L, "100000000001", customer(7L, "owner@test.local"));
        destination = account(2L, "100000000002", customer(8L, "other@test.local"));
    }

    @Test
    void withdrawalBeyondBalanceIsRejectedAndNothingIsWritten() {
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(source));

        assertThatThrownBy(() -> service.withdraw(1L, principal, "withdraw-1",
                new DepositWithdrawRequest(new BigDecimal("10.00"), null)))
                .isInstanceOf(InsufficientBalanceException.class);
        verify(transactionRepository, never()).saveAndFlush(any(Transaction.class));
    }

    @Test
    void depositIntoFrozenAccountIsRejected() {
        source.changeStatus(AccountStatus.FROZEN);
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(source));

        assertThatThrownBy(() -> service.deposit(1L, principal, "deposit-frozen-1",
                new DepositWithdrawRequest(new BigDecimal("10.00"), null)))
                .isInstanceOf(InvalidAccountStateException.class);
        verify(transactionRepository, never()).saveAndFlush(any(Transaction.class));
    }

    @Test
    void transferToOwnAccountNumberIsRejected() {
        when(accountRepository.findByAccountNumber("100000000001")).thenReturn(Optional.of(source));

        assertThatThrownBy(() -> service.transfer(principal, "self-1",
                new TransferRequest(1L, "100000000001", new BigDecimal("5.00"), null)))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void transferMovesMoneyAndWritesTwoLegsUnderOneReference() {
        source.credit(new BigDecimal("500.0000"));
        when(accountRepository.findByAccountNumber("100000000002")).thenReturn(Optional.of(destination));
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(source));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(destination));
        when(transactionRepository.saveAndFlush(any(Transaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TransferResponse result = service.transfer(principal, "transfer-1",
                new TransferRequest(1L, "100000000002", new BigDecimal("10.00"), "rent"));

        assertThat(result.sourceBalance()).isEqualByComparingTo("490.0000");
        assertThat(destination.getBalance()).isEqualByComparingTo("10.0000");
        assertThat(result.destinationAccountNumber()).isEqualTo("100000000002");

        ArgumentCaptor<Transaction> legs = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository, times(2)).saveAndFlush(legs.capture());
        Transaction out = legs.getAllValues().get(0);
        Transaction in = legs.getAllValues().get(1);
        assertThat(out.getTransactionType()).isEqualTo(TransactionType.TRANSFER_OUT);
        assertThat(out.getDirection()).isEqualTo(Direction.DEBIT);
        assertThat(in.getTransactionType()).isEqualTo(TransactionType.TRANSFER_IN);
        assertThat(in.getDirection()).isEqualTo(Direction.CREDIT);
        assertThat(out.getReferenceId()).isEqualTo(in.getReferenceId());
    }

    @Test
    void replayReturnsTheOriginalResultWithoutMovingMoney() {
        source.credit(new BigDecimal("500.0000"));
        UUID reference = UUID.randomUUID();
        Transaction original = new Transaction(reference, "42:transfer-replay_OUT", source, destination,
                TransactionType.TRANSFER_OUT, Direction.DEBIT, new BigDecimal("10.0000"), null);
        ReflectionTestUtils.setField(original, "transactionId", 99L);

        when(accountRepository.findByAccountNumber("100000000002")).thenReturn(Optional.of(destination));
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(source));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(destination));
        when(transactionRepository.findByIdempotencyKey("42:transfer-replay_OUT")).thenReturn(Optional.of(original));
        when(transactionRepository.balanceAfter(1L, 99L, Direction.CREDIT, Direction.DEBIT))
                .thenReturn(new BigDecimal("490.0000"));

        TransferResponse result = service.transfer(principal, "transfer-replay",
                new TransferRequest(1L, "100000000002", new BigDecimal("10.00"), null));

        assertThat(result.referenceId()).isEqualTo(reference);
        assertThat(result.sourceBalance()).isEqualByComparingTo("490.0000");
        assertThat(source.getBalance()).isEqualByComparingTo("500.0000");
        verify(transactionRepository, never()).saveAndFlush(any(Transaction.class));
    }

    @Test
    void sameKeyWithADifferentAmountIsAConflict() {
        source.credit(new BigDecimal("500.0000"));
        Transaction original = new Transaction(UUID.randomUUID(), "42:transfer-conflict_OUT", source, destination,
                TransactionType.TRANSFER_OUT, Direction.DEBIT, new BigDecimal("10.0000"), null);

        when(accountRepository.findByAccountNumber("100000000002")).thenReturn(Optional.of(destination));
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(source));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(destination));
        when(transactionRepository.findByIdempotencyKey("42:transfer-conflict_OUT")).thenReturn(Optional.of(original));

        assertThatThrownBy(() -> service.transfer(principal, "transfer-conflict",
                new TransferRequest(1L, "100000000002", new BigDecimal("25.00"), null)))
                .isInstanceOf(DuplicateResourceException.class);
    }

    private static Customer customer(long id, String email) {
        Customer customer = new Customer(new User(email, "hash", Role.CUSTOMER), "Name", email, "ABCDE1234F");
        ReflectionTestUtils.setField(customer, "customerId", id);
        return customer;
    }

    private static Account account(long id, String number, Customer owner) {
        Account account = new Account(number, owner, AccountType.SAVINGS, new BigDecimal("4.00"));
        ReflectionTestUtils.setField(account, "accountId", id);
        return account;
    }
}
