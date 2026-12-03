package com.dbu.noncafe.otp;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "otp_challenges")
public class OtpChallenge implements Persistable<UUID> {
    @Id private UUID id;
    @Column(name = "student_id", nullable = false, length = 32) private String studentId;
    @Column(name = "code_hmac", nullable = false, length = 64) private String codeHmac;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private OtpStatus status;
    @Column(nullable = false) private int attempts;
    @Column(name = "max_attempts", nullable = false) private int maxAttempts;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "consumed_at") private Instant consumedAt;

    // Lets Spring Data INSERT directly instead of running a useless SELECT first (faster).
    @Transient private boolean newEntity = true;

    protected OtpChallenge() {}

    public OtpChallenge(UUID id, String studentId, String codeHmac, int maxAttempts, Instant createdAt, Instant expiresAt) {
        this.id = id;
        this.studentId = studentId;
        this.codeHmac = codeHmac;
        this.status = OtpStatus.ACTIVE;
        this.attempts = 0;
        this.maxAttempts = maxAttempts;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    @PostLoad @PostPersist void markNotNew() { this.newEntity = false; }

    @Override public UUID getId() { return id; }
    @Override public boolean isNew() { return newEntity; }
    public String getStudentId() { return studentId; }
    public String getCodeHmac() { return codeHmac; }
    public OtpStatus getStatus() { return status; }
    public void setStatus(OtpStatus status) { this.status = status; }
    public int getAttempts() { return attempts; }
    public void setAttempts(int attempts) { this.attempts = attempts; }
    public int getMaxAttempts() { return maxAttempts; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getConsumedAt() { return consumedAt; }
    public void setConsumedAt(Instant consumedAt) { this.consumedAt = consumedAt; }
}
