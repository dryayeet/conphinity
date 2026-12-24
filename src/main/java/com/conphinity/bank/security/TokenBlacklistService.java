package com.conphinity.bank.security;

import com.conphinity.bank.model.entity.RevokedToken;
import com.conphinity.bank.repository.RevokedTokenRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** PostgreSQL-backed logout revocation (V3). */
@Service
public class TokenBlacklistService {

    private final RevokedTokenRepository revokedTokenRepository;

    public TokenBlacklistService(RevokedTokenRepository revokedTokenRepository) {
        this.revokedTokenRepository = revokedTokenRepository;
    }

    @Transactional
    public void revoke(String jti, Long userId, Instant expiresAt) {
        revokedTokenRepository.save(new RevokedToken(jti, userId, expiresAt));
    }

    @Transactional(readOnly = true)
    public boolean isRevoked(String jti) {
        return revokedTokenRepository.existsById(jti);
    }

    /** Nightly. Safe on every node at once, because it only deletes rows that have already expired. */
    @Scheduled(cron = "0 30 3 * * ?", zone = "Asia/Kolkata")
    @Transactional
    public int purgeExpired() {
        return revokedTokenRepository.deleteExpired(Instant.now());
    }
}
