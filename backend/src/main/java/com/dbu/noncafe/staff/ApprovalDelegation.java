package com.dbu.noncafe.staff;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** Explicit, time-limited, revocable permission for a CAFE_EMPLOYEE to approve/reject. Granted only by a CAFE_MANAGER. */
@Entity
@Table(name = "approval_delegations")
public class ApprovalDelegation {
    @Id public UUID id;
    @Column(name = "delegate_id", nullable = false) public UUID delegateId;
    @Column(name = "granted_by", nullable = false) public UUID grantedBy;
    @Column(nullable = false) public String reason;
    @Column(name = "valid_from", nullable = false) public Instant validFrom;
    @Column(name = "valid_until", nullable = false) public Instant validUntil;
    @Column(name = "revoked_at") public Instant revokedAt;
    @Column(name = "revoked_by") public UUID revokedBy;
    @Column(name = "created_at", nullable = false) public Instant createdAt;

    public ApprovalDelegation() {}
}
