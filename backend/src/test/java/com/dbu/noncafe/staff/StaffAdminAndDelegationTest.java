package com.dbu.noncafe.staff;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.dbu.noncafe.audit.AuditService;
import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.ErrorCode;
import com.dbu.noncafe.security.Roles;
import com.dbu.noncafe.security.StaffPrincipal;
import com.dbu.noncafe.support.Fixtures;
import com.dbu.noncafe.support.MutableClock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@ExtendWith(MockitoExtension.class)
class StaffAdminAndDelegationTest {
    @Mock StaffUserRepository users;
    @Mock ApprovalDelegationRepository delegationRepo;
    @Mock AuditService audit;

    private final MutableClock clock = new MutableClock(Instant.parse("2026-03-01T10:00:00Z"));
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final StaffPrincipal ict = Fixtures.staff(Roles.ICT_ADMIN);
    private final StaffPrincipal manager = Fixtures.staff(Roles.CAFE_MANAGER);
    private final StaffPrincipal employee = Fixtures.staff(Roles.CAFE_EMPLOYEE);
    private StaffAdminService admin;
    private DelegationService delegations;

    @BeforeEach
    void setUp() {
        admin = new StaffAdminService(users, encoder, audit, clock);
        delegations = new DelegationService(delegationRepo, users, audit, clock);
    }

    private StaffUser user(String name, String role, boolean enabled) {
        StaffUser u = new StaffUser();
        u.id = UUID.randomUUID();
        u.username = name;
        u.email = name + "@staff.demo.invalid";
        u.displayName = name;
        u.passwordHash = "x";
        u.role = role;
        u.enabled = enabled;
        return u;
    }

    private ErrorCode code(Runnable r) { return assertThrows(ApiException.class, r::run).getCode(); }

    @Test
    void onlyIctAdminManagesAccounts() {
        for (StaffPrincipal other : List.of(manager, employee, Fixtures.staff(Roles.FINANCE_EMPLOYEE))) {
            assertEquals(ErrorCode.FORBIDDEN, code(() -> admin.list(other)));
            assertEquals(ErrorCode.FORBIDDEN, code(() -> admin.create(other, new StaffDtos.CreateStaffRequest("new.user", "n@x.invalid", "New", Roles.CAFE_EMPLOYEE), "ip")));
        }
    }

    @Test
    void create_returnsAOneTimeTemporaryPassword_thatMeetsThePolicy_andStoresOnlyAHash() {
        when(users.findByUsernameIgnoreCase("new.user")).thenReturn(Optional.empty());

        StaffDtos.StaffCreated c = admin.create(ict, new StaffDtos.CreateStaffRequest("new.user", "n@x.invalid", "New User", Roles.CAFE_EMPLOYEE), "ip");

        assertTrue(c.temporaryPassword().length() >= 12);
        assertTrue(c.temporaryPassword().chars().anyMatch(Character::isDigit));
        verify(users).save(org.mockito.ArgumentMatchers.<StaffUser>argThat(s -> s.mustChangePassword && !s.passwordHash.equals(c.temporaryPassword())
                && encoder.matches(c.temporaryPassword(), s.passwordHash)));
        assertEquals(ErrorCode.VALIDATION_ERROR, code(() -> admin.create(ict, new StaffDtos.CreateStaffRequest("x.y", "n@x.invalid", "N", "SUPERUSER"), "ip")));
    }

    @Test
    void duplicateUsername_isRefused() {
        when(users.findByUsernameIgnoreCase("taken")).thenReturn(Optional.of(user("taken", Roles.CAFE_EMPLOYEE, true)));
        assertEquals(ErrorCode.CONFLICT, code(() -> admin.create(ict, new StaffDtos.CreateStaffRequest("taken", "n@x.invalid", "N", Roles.CAFE_EMPLOYEE), "ip")));
    }

    @Test
    void cannotDisableOrDemoteYourselfOrTheLastActiveIctAdmin() {
        StaffUser me = user("me", Roles.ICT_ADMIN, true);
        me.id = ict.id();
        when(users.findById(ict.id())).thenReturn(Optional.of(me));
        assertEquals(ErrorCode.INVALID_STATE, code(() -> admin.update(ict, ict.id().toString(), new StaffDtos.UpdateStaffRequest(false, null), "ip")));
        assertEquals(ErrorCode.INVALID_STATE, code(() -> admin.update(ict, ict.id().toString(), new StaffDtos.UpdateStaffRequest(null, Roles.CAFE_EMPLOYEE), "ip")));

        StaffUser lastAdmin = user("only.admin", Roles.ICT_ADMIN, true);
        when(users.findById(lastAdmin.id)).thenReturn(Optional.of(lastAdmin));
        when(users.countByRoleAndEnabledTrue(Roles.ICT_ADMIN)).thenReturn(1L);
        assertEquals(ErrorCode.INVALID_STATE, code(() -> admin.update(ict, lastAdmin.id.toString(), new StaffDtos.UpdateStaffRequest(false, null), "ip")));
    }

    @Test
    void resetPassword_forcesAChangeAtNextSignIn_andClearsTheLock() {
        StaffUser u = user("someone", Roles.CAFE_EMPLOYEE, true);
        u.lockedUntil = clock.instant().plus(Duration.ofMinutes(10));
        u.mustChangePassword = false;
        when(users.findById(u.id)).thenReturn(Optional.of(u));
        StaffDtos.StaffCreated c = admin.resetPassword(ict, u.id.toString(), "ip");
        assertTrue(u.mustChangePassword);
        assertNull(u.lockedUntil);
        assertTrue(encoder.matches(c.temporaryPassword(), u.passwordHash));
    }

    // ---------------------------------------------------------------- delegated approval

    @Test
    void onlyAManagerCanGrant_onlyToAnActiveEmployee_forAtMost30Days() {
        StaffUser emp = user("emp", Roles.CAFE_EMPLOYEE, true);
        when(users.findById(emp.id)).thenReturn(Optional.of(emp));
        Instant in7 = clock.instant().plus(Duration.ofDays(7));
        var req = new StaffDtos.DelegationRequest(emp.id.toString(), "Manager on leave", in7);

        assertEquals(ErrorCode.FORBIDDEN, code(() -> delegations.grant(employee, req, "ip")));
        assertEquals(ErrorCode.FORBIDDEN, code(() -> delegations.grant(ict, req, "ip")));
        assertEquals(ErrorCode.VALIDATION_ERROR, code(() -> delegations.grant(manager,
                new StaffDtos.DelegationRequest(emp.id.toString(), "too long", clock.instant().plus(Duration.ofDays(31))), "ip")));
        assertEquals(ErrorCode.VALIDATION_ERROR, code(() -> delegations.grant(manager,
                new StaffDtos.DelegationRequest(emp.id.toString(), "in the past", clock.instant().minusSeconds(5)), "ip")));

        StaffDtos.DelegationRow row = delegations.grant(manager, req, "ip");
        assertTrue(row.active());
        verify(audit).record(any(), any(), org.mockito.ArgumentMatchers.eq("DELEGATION_GRANTED"), any(), any(), any(), any(), any());

        StaffUser mgr2 = user("mgr2", Roles.CAFE_MANAGER, true);
        when(users.findById(mgr2.id)).thenReturn(Optional.of(mgr2));
        assertEquals(ErrorCode.VALIDATION_ERROR, code(() -> delegations.grant(manager, new StaffDtos.DelegationRequest(mgr2.id.toString(), "x for manager", in7), "ip")));
    }

    @Test
    void revoke_isManagerOnly_andAudited() {
        ApprovalDelegation d = new ApprovalDelegation();
        d.id = UUID.randomUUID();
        when(delegationRepo.findById(d.id)).thenReturn(Optional.of(d));
        assertEquals(ErrorCode.FORBIDDEN, code(() -> delegations.revoke(employee, d.id.toString(), "ip")));
        delegations.revoke(manager, d.id.toString(), "ip");
        assertNotNull(d.revokedAt);
        verify(audit).record(any(), any(), org.mockito.ArgumentMatchers.eq("DELEGATION_REVOKED"), any(), any(), any(), any(), any());
    }

    @Test
    void managersCanListDelegableEmployees_withoutSeeingTheFullStaffList() {
        when(users.findAllByOrderByUsernameAsc()).thenReturn(List.of(user("a", Roles.CAFE_EMPLOYEE, true), user("b", Roles.CAFE_EMPLOYEE, false),
                user("c", Roles.ICT_ADMIN, true), user("d", Roles.CAFE_MANAGER, true)));
        assertEquals(1, delegations.employees(manager).size());
        assertEquals(ErrorCode.FORBIDDEN, code(() -> delegations.employees(ict)));
    }
}
