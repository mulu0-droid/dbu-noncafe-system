package com.dbu.noncafe.audit;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "audit_logs")
public class AuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "occurred_at", nullable = false) private Instant occurredAt;
    @Column(name = "actor_type", nullable = false, length = 20) private String actorType;
    @Column(name = "actor_id", length = 64) private String actorId;
    @Column(nullable = false, length = 60) private String action;
    @Column(nullable = false, length = 40) private String outcome;
    @Column(length = 500) private String detail;
    @Column(name = "client_ip", length = 45) private String clientIp;
    @Column(name = "target_type", length = 30) private String targetType;
    @Column(name = "target_id", length = 64) private String targetId;

    protected AuditLog() {}

    public AuditLog(Instant occurredAt, String actorType, String actorId, String action, String outcome,
                    String detail, String clientIp, String targetType, String targetId) {
        this.targetType = targetType;
        this.targetId = targetId;
        this.occurredAt = occurredAt;
        this.actorType = actorType;
        this.actorId = actorId;
        this.action = action;
        this.outcome = outcome;
        this.detail = detail;
        this.clientIp = clientIp;
    }

    public Long getId() { return id; }
    public Instant getOccurredAt() { return occurredAt; }
    public String getActorType() { return actorType; }
    public String getActorId() { return actorId; }
    public String getAction() { return action; }
    public String getOutcome() { return outcome; }
    public String getDetail() { return detail; }
    public String getTargetType() { return targetType; }
    public String getTargetId() { return targetId; }
}

