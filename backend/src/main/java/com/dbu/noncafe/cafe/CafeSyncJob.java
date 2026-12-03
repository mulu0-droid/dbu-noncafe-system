package com.dbu.noncafe.cafe;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "cafe_sync_jobs")
public class CafeSyncJob {
    public static final String PENDING = "PENDING";
    public static final String SUCCESS = "SUCCESS";
    public static final String FAILED = "FAILED";

    @Id public UUID id;
    @Column(name = "registration_id", nullable = false, unique = true) public UUID registrationId; // ONE job per registration
    @Column(name = "idempotency_key", nullable = false, unique = true) public String idempotencyKey;
    @Column(nullable = false) public String status;
    @Column(nullable = false) public int attempts;
    @Column(name = "next_attempt_at", nullable = false) public Instant nextAttemptAt;
    @Column(name = "last_error") public String lastError;
    @Column(name = "external_ref") public String externalRef;
    @Column(name = "confirmed_at") public Instant confirmedAt;
    @Column(name = "created_at", nullable = false) public Instant createdAt;
    @Column(name = "updated_at", nullable = false) public Instant updatedAt;

    public CafeSyncJob() {}
}
