package com.dbu.noncafe.staff;

import com.dbu.noncafe.audit.AuditService;
import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.ErrorCode;
import com.dbu.noncafe.security.Roles;
import com.dbu.noncafe.security.StaffPrincipal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Technical account management. ICT_ADMIN only. It can create accounts but has no say in applications. */
@Service
public class StaffAdminService {
    private static final String ALPHABET = "abcdefghijkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final StaffUserRepository users;
    private final PasswordEncoder encoder;
    private final AuditService audit;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public StaffAdminService(StaffUserRepository users, PasswordEncoder encoder, AuditService audit, Clock clock) {
        this.users = users;
        this.encoder = encoder;
        this.audit = audit;
        this.clock = clock;
    }

    private static void requireIct(StaffPrincipal actor) {
        if (!actor.hasRole(Roles.ICT_ADMIN)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
    }

    @Transactional(readOnly = true)
    public List<StaffDtos.StaffRow> list(StaffPrincipal actor) {
        requireIct(actor);
        Instant now = clock.instant();
        return users.findAllByOrderByUsernameAsc().stream().map(s -> row(s, now)).toList();
    }

    @Transactional
    public StaffDtos.StaffCreated create(StaffPrincipal actor, StaffDtos.CreateStaffRequest req, String ip) {
        requireIct(actor);
        if (!Roles.isStaffRole(req.role())) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Unknown role.");
        }
        String username = req.username().toLowerCase(Locale.ROOT);
        if (users.findByUsernameIgnoreCase(username).isPresent()) {
            throw new ApiException(ErrorCode.CONFLICT, "That username is already taken.");
        }
        String temp = tempPassword();
        StaffUser s = new StaffUser();
        s.id = UUID.randomUUID();
        s.username = username;
        s.email = req.email().trim();
        s.displayName = req.displayName().trim();
        s.passwordHash = encoder.encode(temp);
        s.role = req.role();
        s.enabled = true;
        s.mustChangePassword = true;
        s.createdAt = clock.instant();
        s.createdBy = actor.username();
        users.save(s);
        audit.record("STAFF", actor.username(), "STAFF_CREATED", "SUCCESS", "role " + s.role, ip, "STAFF", username);
        return new StaffDtos.StaffCreated(row(s, clock.instant()), temp);
    }

    @Transactional
    public StaffDtos.StaffRow update(StaffPrincipal actor, String id, StaffDtos.UpdateStaffRequest req, String ip) {
        requireIct(actor);
        StaffUser s = users.findById(StaffDtos.uuid(id)).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        boolean self = s.id.equals(actor.id());
        if (req.role() != null && !req.role().equals(s.role)) {
            if (!Roles.isStaffRole(req.role())) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Unknown role.");
            }
            if (self) {
                throw new ApiException(ErrorCode.INVALID_STATE, "You cannot change your own role.");
            }
            guardLastAdmin(s, req.role().equals(Roles.ICT_ADMIN), s.enabled);
            audit.record("STAFF", actor.username(), "STAFF_ROLE_CHANGED", "SUCCESS", s.role + " -> " + req.role(), ip, "STAFF", s.username);
            s.role = req.role();
        }
        if (req.enabled() != null && req.enabled() != s.enabled) {
            if (self) {
                throw new ApiException(ErrorCode.INVALID_STATE, "You cannot disable your own account.");
            }
            guardLastAdmin(s, s.role.equals(Roles.ICT_ADMIN), req.enabled());
            s.enabled = req.enabled();
            audit.record("STAFF", actor.username(), req.enabled() ? "STAFF_ENABLED" : "STAFF_DISABLED", "SUCCESS", null, ip, "STAFF", s.username);
        }
        return row(s, clock.instant());
    }

    @Transactional
    public StaffDtos.StaffCreated resetPassword(StaffPrincipal actor, String id, String ip) {
        requireIct(actor);
        StaffUser s = users.findById(StaffDtos.uuid(id)).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        String temp = tempPassword();
        s.passwordHash = encoder.encode(temp);
        s.mustChangePassword = true;
        s.failedAttempts = 0;
        s.lockedUntil = null;
        audit.record("STAFF", actor.username(), "STAFF_PASSWORD_RESET", "SUCCESS", null, ip, "STAFF", s.username);
        return new StaffDtos.StaffCreated(row(s, clock.instant()), temp);
    }

    /** Never leave the system without an active ICT_ADMIN. */
    private void guardLastAdmin(StaffUser s, boolean staysAdminAfterChange, boolean staysEnabledAfterChange) {
        boolean wasActiveAdmin = Roles.ICT_ADMIN.equals(s.role) && s.enabled;
        boolean willBeActiveAdmin = staysAdminAfterChange && staysEnabledAfterChange;
        if (wasActiveAdmin && !willBeActiveAdmin && users.countByRoleAndEnabledTrue(Roles.ICT_ADMIN) <= 1) {
            throw new ApiException(ErrorCode.INVALID_STATE, "At least one active ICT_ADMIN must remain.");
        }
    }

    private String tempPassword() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 16; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb + "7a"; // guarantees a digit and a letter for the policy
    }

    private static StaffDtos.StaffRow row(StaffUser s, Instant now) {
        return new StaffDtos.StaffRow(s.id.toString(), s.username, s.displayName, s.email, s.role, s.enabled,
                s.lockedUntil != null && s.lockedUntil.isAfter(now), s.lastLoginAt);
    }
}
