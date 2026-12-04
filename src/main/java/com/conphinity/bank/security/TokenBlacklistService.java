package com.conphinity.bank.security;

import com.conphinity.bank.model.entity.RevokedToken;
import com.conphinity.bank.repository.RevokedTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** PostgreSQL-backed logout revocation (V3). Purge is for a scheduler to call later. */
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

    @Transactional
    public int purgeExpired() {
        return revokedTokenRepository.deleteExpired(Instant.now());
    }
}
