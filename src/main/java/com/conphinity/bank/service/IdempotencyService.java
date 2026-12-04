package com.conphinity.bank.service;

import com.conphinity.bank.model.entity.IdempotencyRecord;
import com.conphinity.bank.repository.IdempotencyRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.StringJoiner;

/** General idempotency store for non-ledger operations. Ledger keys live on transactions. */
@Service
public class IdempotencyService {

    /** Letters, digits, and hyphens, 8 to 64 characters. Keeps the scoped key under the 100-character column limit. */
    public static final String KEY_PATTERN = "^[A-Za-z0-9-]{8,64}$";

    private final IdempotencyRecordRepository repository;

    public IdempotencyService(IdempotencyRecordRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Optional<IdempotencyRecord> find(Long userId, String operation, String idempotencyKey) {
        return repository.findByUserIdAndOperationAndIdempotencyKey(userId, operation, idempotencyKey);
    }

    /** Must run inside the operation's own transaction, so the record commits or rolls back with it. */
    @Transactional(propagation = Propagation.MANDATORY)
    public IdempotencyRecord record(Long userId, String operation, String idempotencyKey, String requestHash,
                                    String resourceType, String resourceId, int responseStatus, String responseBody) {
        return repository.saveAndFlush(new IdempotencyRecord(
                userId, operation, idempotencyKey, requestHash, resourceType, resourceId, responseStatus, responseBody));
    }

    /** SHA-256 over the request fields, so a reused key with a different payload is detected. */
    public static String hash(Object... parts) {
        StringJoiner joiner = new StringJoiner("|");
        for (Object part : parts) {
            joiner.add(String.valueOf(part));
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(joiner.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }
}
