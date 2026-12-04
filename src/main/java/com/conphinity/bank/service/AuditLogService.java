package com.conphinity.bank.service;

import com.conphinity.bank.model.entity.AuditLog;
import com.conphinity.bank.model.entity.User;
import com.conphinity.bank.repository.AuditLogRepository;
import com.conphinity.bank.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Security-sensitive events only, per the spec: logins and failures, account freezes and closures,
 * and interest job runs. Routine ledger movements are not audited here, because transactions is
 * already the immutable record of them.
 */
@Service
public class AuditLogService {

    public static final String LOGIN_SUCCESS = "LOGIN_SUCCESS";
    public static final String LOGIN_FAILED = "LOGIN_FAILED";
    public static final String LOGOUT = "LOGOUT";
    public static final String CUSTOMER_REGISTERED = "CUSTOMER_REGISTERED";
    public static final String ACCOUNT_FROZEN = "ACCOUNT_FROZEN";
    public static final String ACCOUNT_UNFROZEN = "ACCOUNT_UNFROZEN";
    public static final String ACCOUNT_CLOSED = "ACCOUNT_CLOSED";
    public static final String INTEREST_JOB_RUN = "INTEREST_JOB_RUN";

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    public AuditLogService(AuditLogRepository auditLogRepository, UserRepository userRepository) {
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
    }

    /** Joins the caller's transaction when there is one, so the audit row commits with the event. */
    @Transactional
    public void record(Long actorUserId, String action, String targetEntity, String targetId,
                       String ipAddress, String detailsJson) {
        User actor = actorUserId == null ? null : userRepository.getReferenceById(actorUserId);
        auditLogRepository.save(new AuditLog(actor, action, targetEntity, targetId, ipAddress, detailsJson));
    }
}
