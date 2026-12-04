package com.conphinity.bank.model.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

/** Append-only security audit record (UPDATE/DELETE revoked at DB role level). */
@Entity
@Immutable
@Table(name = "audit_logs")
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "audit_id")
    private Long auditId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_user_id")
    private User actor;

    @Column(nullable = false, length = 50)
    private String action;

    @Column(name = "target_entity", length = 50)
    private String targetEntity;

    @Column(name = "target_id", length = 64)
    private String targetId;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String details;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected AuditLog() {
    }

    public AuditLog(User actor, String action, String targetEntity, String targetId,
                    String ipAddress, String detailsJson) {
        this.actor = actor;
        this.action = action;
        this.targetEntity = targetEntity;
        this.targetId = targetId;
        this.ipAddress = ipAddress;
        this.details = detailsJson;
    }

    public Long getAuditId() { return auditId; }
    public User getActor() { return actor; }
    public String getAction() { return action; }
    public String getTargetEntity() { return targetEntity; }
    public String getTargetId() { return targetId; }
    public String getIpAddress() { return ipAddress; }
    public String getDetails() { return details; }
    public Instant getCreatedAt() { return createdAt; }
}
