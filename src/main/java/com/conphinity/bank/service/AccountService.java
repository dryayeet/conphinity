package com.conphinity.bank.service;

import com.conphinity.bank.dto.account.AccountResponse;
import com.conphinity.bank.dto.account.OpenAccountRequest;
import com.conphinity.bank.dto.admin.AdminAccountView;
import com.conphinity.bank.dto.admin.AdminCustomerSummary;
import com.conphinity.bank.dto.customer.CustomerResponse;
import com.conphinity.bank.exception.AccountNumberUnavailableException;
import com.conphinity.bank.exception.DuplicateResourceException;
import com.conphinity.bank.exception.InvalidAccountStateException;
import com.conphinity.bank.exception.ResourceNotFoundException;
import com.conphinity.bank.exception.UnauthorizedAccessException;
import com.conphinity.bank.model.entity.Account;
import com.conphinity.bank.model.entity.Customer;
import com.conphinity.bank.model.entity.IdempotencyRecord;
import com.conphinity.bank.model.enums.AccountStatus;
import com.conphinity.bank.model.enums.AccountType;
import com.conphinity.bank.model.enums.CustomerStatus;
import com.conphinity.bank.model.enums.Role;
import com.conphinity.bank.repository.AccountRepository;
import com.conphinity.bank.repository.CustomerRepository;
import com.conphinity.bank.security.UserPrincipal;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class AccountService {

    static final String OPERATION_OPEN_ACCOUNT = "OPEN_ACCOUNT";

    private static final int ACCOUNT_NUMBER_LENGTH = 12;
    private static final int MAX_NUMBER_ATTEMPTS = 5;

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final IdempotencyService idempotencyService;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper;
    private final AuditLogService auditLogService;
    private final BigDecimal savingsRate;
    private final BigDecimal currentRate;
    private final SecureRandom random = new SecureRandom();

    public AccountService(AccountRepository accountRepository,
                          CustomerRepository customerRepository,
                          IdempotencyService idempotencyService,
                          TransactionTemplate transactionTemplate,
                          ObjectMapper objectMapper,
                          AuditLogService auditLogService,
                          @Value("${app.accounts.savings-interest-rate}") BigDecimal savingsRate,
                          @Value("${app.accounts.current-interest-rate}") BigDecimal currentRate) {
        this.accountRepository = accountRepository;
        this.customerRepository = customerRepository;
        this.idempotencyService = idempotencyService;
        this.transactionTemplate = transactionTemplate;
        this.objectMapper = objectMapper;
        this.auditLogService = auditLogService;
        this.savingsRate = savingsRate.setScale(2);
        this.currentRate = currentRate.setScale(2);
    }

    /**
     * Opens a zero-balance account and is idempotent. The idempotency check runs first, then the
     * write runs in its own transaction. A concurrent duplicate that loses the race reads the
     * committed record and returns it.
     */
    public AccountResponse open(OpenAccountRequest request, UserPrincipal principal, String idempotencyKey) {
        Long userId = principal.getUserId();
        Long customerId = resolveCustomerId(request, principal);
        String requestHash = IdempotencyService.hash(customerId, request.accountType());

        Optional<IdempotencyRecord> previous =
                idempotencyService.find(userId, OPERATION_OPEN_ACCOUNT, idempotencyKey);
        if (previous.isPresent()) {
            return replayOpen(previous.get(), requestHash);
        }

        try {
            return transactionTemplate.execute(status ->
                    createAccount(userId, idempotencyKey, requestHash, customerId, request.accountType()));
        } catch (DataIntegrityViolationException ex) {
            return idempotencyService.find(userId, OPERATION_OPEN_ACCOUNT, idempotencyKey)
                    .map(record -> replayOpen(record, requestHash))
                    .orElseThrow(() -> new DuplicateResourceException("Conflicting request, please retry"));
        }
    }

    private AccountResponse createAccount(Long userId, String idempotencyKey, String requestHash,
                                          Long customerId, AccountType type) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
        if (customer.getStatus() != CustomerStatus.ACTIVE) {
            throw new InvalidAccountStateException("Customer is not active");
        }
        BigDecimal rate = type == AccountType.SAVINGS ? savingsRate : currentRate;
        Account account = accountRepository.saveAndFlush(
                new Account(nextAccountNumber(), customer, type, rate));
        AccountResponse response = toResponse(account);
        idempotencyService.record(userId, OPERATION_OPEN_ACCOUNT, idempotencyKey, requestHash,
                "ACCOUNT", String.valueOf(account.getAccountId()), HttpStatus.CREATED.value(),
                writeJson(response));
        return response;
    }

    private AccountResponse replayOpen(IdempotencyRecord record, String requestHash) {
        if (!record.getRequestHash().equals(requestHash)) {
            throw new DuplicateResourceException("Idempotency-Key was already used for a different request");
        }
        return readJson(record.getResponseBody());
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccount(Long accountId, UserPrincipal principal) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
        validateOwnership(account, principal);
        return toResponse(account);
    }

    /** IDOR check: customers act only on accounts they own. Admins are not restricted. */
    public void validateOwnership(Account account, UserPrincipal principal) {
        if (principal.getRole() == Role.ADMIN) {
            return;
        }
        Long ownerId = account.getCustomer().getCustomerId();
        if (principal.getCustomerId() == null || !principal.getCustomerId().equals(ownerId)) {
            throw new UnauthorizedAccessException("Access denied");
        }
    }

    @Transactional(readOnly = true)
    public List<AdminAccountView> listAccounts(AccountStatus status, AccountType accountType) {
        Specification<Account> spec = (root, query, cb) -> cb.conjunction();
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (accountType != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("accountType"), accountType));
        }
        return accountRepository.findAll(spec, Sort.by("accountId")).stream()
                .map(a -> new AdminAccountView(
                        a.getAccountId(),
                        a.getAccountNumber(),
                        a.getCustomer().getCustomerId(),
                        a.getCustomer().getFullName(),
                        a.getAccountType(),
                        a.getStatus(),
                        a.getBalance(),
                        a.getInterestRate(),
                        a.getCreatedAt()))
                .toList();
    }

    /** Admin freeze, unfreeze, or close. The row is locked, so it serialises with money movements. */
    @Transactional
    public AccountResponse changeStatus(Long accountId, AccountStatus target, String reason,
                                        UserPrincipal admin, String ipAddress) {
        Account account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
        AccountStatus previous = account.getStatus();
        account.changeStatus(target);

        String action;
        if (target == AccountStatus.FROZEN) {
            action = AuditLogService.ACCOUNT_FROZEN;
        } else if (target == AccountStatus.CLOSED) {
            action = AuditLogService.ACCOUNT_CLOSED;
        } else {
            action = AuditLogService.ACCOUNT_UNFROZEN;
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("from", previous.name());
        details.put("to", target.name());
        details.put("reason", reason == null ? "" : reason);
        auditLogService.record(admin.getUserId(), action, "ACCOUNT", String.valueOf(accountId),
                ipAddress, toJson(details));
        return toResponse(account);
    }

    private Long resolveCustomerId(OpenAccountRequest request, UserPrincipal principal) {
        if (principal.getRole() == Role.CUSTOMER) {
            if (principal.getCustomerId() == null) {
                throw new UnauthorizedAccessException("Access denied");
            }
            return principal.getCustomerId();
        }
        if (request.customerId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "customerId is required");
        }
        return request.customerId();
    }

    /** 12 random digits, leading digit non-zero. Retries are bounded, and exhaustion is a clear 503. */
    private String nextAccountNumber() {
        for (int attempt = 0; attempt < MAX_NUMBER_ATTEMPTS; attempt++) {
            StringBuilder sb = new StringBuilder(ACCOUNT_NUMBER_LENGTH);
            sb.append((char) ('1' + random.nextInt(9)));
            for (int i = 1; i < ACCOUNT_NUMBER_LENGTH; i++) {
                sb.append((char) ('0' + random.nextInt(10)));
            }
            String candidate = sb.toString();
            if (!accountRepository.existsByAccountNumber(candidate)) {
                return candidate;
            }
        }
        throw new AccountNumberUnavailableException("Could not allocate an account number. Please retry.");
    }

    private String writeJson(AccountResponse response) {
        try {
            return objectMapper.writeValueAsString(response);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not serialize account response", ex);
        }
    }

    private AccountResponse readJson(String json) {
        try {
            return objectMapper.readValue(json, AccountResponse.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not read stored account response", ex);
        }
    }

    private String toJson(Map<String, Object> values) {
        try {
            return objectMapper.writeValueAsString(values);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not serialize audit details", ex);
        }
    }

    public AccountResponse toResponse(Account account) {
        return new AccountResponse(
                account.getAccountId(),
                account.getAccountNumber(),
                account.getCustomer().getCustomerId(),
                account.getAccountType(),
                account.getStatus(),
                account.getBalance(),
                account.getInterestRate(),
                account.getCreatedAt());
    }
}
