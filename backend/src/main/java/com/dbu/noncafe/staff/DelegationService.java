package com.dbu.noncafe.staff;

import com.dbu.noncafe.audit.AuditService;
import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.ErrorCode;
import com.dbu.noncafe.security.Roles;
import com.dbu.noncafe.security.StaffPrincipal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Delegated approval authority: explicit, time-limited (max 30 days), revocable, and audited when granted, revoked AND used. */
@Service
public class DelegationService {
    static final Duration MAX_LENGTH = Duration.ofDays(30);

    private final ApprovalDelegationRepository delegations;
    private final StaffUserRepository users;
    private final AuditService audit;
    private final Clock clock;

    public DelegationService(ApprovalDelegationRepository delegations, StaffUserRepository users, AuditService audit, Clock clock) {
        this.delegations = delegations;
        this.users = users;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public StaffDtos.DelegationRow grant(StaffPrincipal manager, StaffDtos.DelegationRequest req, String ip) {
        if (!manager.hasRole(Roles.CAFE_MANAGER)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        Instant now = clock.instant();
        StaffUser delegate = users.findById(StaffDtos.uuid(req.delegateId())).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        if (!Roles.CAFE_EMPLOYEE.equals(delegate.role) || !delegate.enabled) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Only an active CAFE_EMPLOYEE can receive delegated approval.");
        }
        if (!req.validUntil().isAfter(now) || req.validUntil().isAfter(now.plus(MAX_LENGTH))) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "A delegation must end in the future and within 30 days.");
        }
        ApprovalDelegation d = new ApprovalDelegation();
        d.id = UUID.randomUUID();
        d.delegateId = delegate.id;
        d.grantedBy = manager.id();
        d.reason = req.reason().trim();
        d.validFrom = now;
        d.validUntil = req.validUntil();
        d.createdAt = now;
        delegations.save(d);
        audit.record("STAFF", manager.username(), "DELEGATION_GRANTED", "SUCCESS",
                "to " + delegate.username + " until " + d.validUntil, ip, "DELEGATION", d.id.toString());
        return row(d, delegate.displayName, now);
    }

    @Transactional
    public void revoke(StaffPrincipal manager, String id, String ip) {
        if (!manager.hasRole(Roles.CAFE_MANAGER)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        ApprovalDelegation d = delegations.findById(StaffDtos.uuid(id)).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        if (d.revokedAt == null) {
            d.revokedAt = clock.instant();
            d.revokedBy = manager.id();
            audit.record("STAFF", manager.username(), "DELEGATION_REVOKED", "SUCCESS", null, ip, "DELEGATION", d.id.toString());
        }
    }

    @Transactional(readOnly = true)
    public List<StaffDtos.DelegationRow> list(StaffPrincipal manager) {
        if (!manager.hasRole(Roles.CAFE_MANAGER)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        Instant now = clock.instant();
        return delegations.findAllByOrderByCreatedAtDesc().stream()
                .map(d -> row(d, users.findById(d.delegateId).map(u -> u.displayName).orElse("?"), now)).toList();
    }

    public record EmployeeRow(String id, String displayName) {}

    @Transactional(readOnly = true)
    public List<EmployeeRow> employees(StaffPrincipal manager) {
        if (!manager.hasRole(Roles.CAFE_MANAGER)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        return users.findAllByOrderByUsernameAsc().stream()
                .filter(u -> u.enabled && Roles.CAFE_EMPLOYEE.equals(u.role))
                .map(u -> new EmployeeRow(u.id.toString(), u.displayName)).toList();
    }

    /** Used by the review service when an employee tries to decide. */
    @Transactional(readOnly = true)
    public Optional<ApprovalDelegation> activeFor(UUID employeeId) {
        Instant now = clock.instant();
        return delegations.findFirstByDelegateIdAndRevokedAtIsNullAndValidFromLessThanEqualAndValidUntilGreaterThan(employeeId, now, now);
    }

    private static StaffDtos.DelegationRow row(ApprovalDelegation d, String name, Instant now) {
        boolean active = d.revokedAt == null && !d.validFrom.isAfter(now) && d.validUntil.isAfter(now);
        return new StaffDtos.DelegationRow(d.id.toString(), d.delegateId.toString(), name, d.reason, d.validFrom,
                d.validUntil, d.revokedAt != null, active);
    }
}
