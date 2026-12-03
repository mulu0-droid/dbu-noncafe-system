package com.dbu.noncafe.review;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.dbu.noncafe.audit.AuditService;
import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.ErrorCode;
import com.dbu.noncafe.eligibility.EligibilityRules;
import com.dbu.noncafe.eligibility.EligibilityRulesRepository;
import com.dbu.noncafe.eligibility.RegistrationPeriod;
import com.dbu.noncafe.eligibility.RegistrationPeriodRepository;
import com.dbu.noncafe.security.Roles;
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

@ExtendWith(MockitoExtension.class)
class AdminConfigServiceTest {
    @Mock RegistrationPeriodRepository periods;
    @Mock EligibilityRulesRepository rulesRepo;
    @Mock AuditService audit;

    private final MutableClock clock = new MutableClock(Instant.parse("2026-03-01T10:00:00Z"));
    private AdminConfigService service;

    @BeforeEach
    void setUp() {
        service = new AdminConfigService(periods, rulesRepo, audit, clock);
    }

    private ErrorCode code(Runnable r) { return assertThrows(ApiException.class, r::run).getCode(); }

    @Test
    void policyOwnerWrites_ictAdminOnlyReads() {
        var owner = Fixtures.staff(Roles.CAFE_MANAGER);
        var ict = Fixtures.staff(Roles.ICT_ADMIN);
        var emp = Fixtures.staff(Roles.CAFE_EMPLOYEE);
        var body = new AdminConfigService.UpdateRules(List.of("active"), List.of(), null, null);
        when(rulesRepo.findById(1)).thenReturn(Optional.of(new EligibilityRules()));

        assertEquals(ErrorCode.FORBIDDEN, code(() -> service.updateRules(ict, body, "ip")));
        assertEquals(ErrorCode.FORBIDDEN, code(() -> service.updateRules(emp, body, "ip")));
        assertDoesNotThrow(() -> service.rules(ict));
        assertEquals(ErrorCode.FORBIDDEN, code(() -> service.rules(emp)));

        AdminConfigService.RulesDto saved = service.updateRules(owner, body, "ip");
        assertEquals(List.of("ACTIVE"), saved.allowedAcademicStatuses()); // normalised
        assertEquals(2, saved.version());                                   // every change bumps the version
        verify(audit).record(any(), any(), org.mockito.ArgumentMatchers.eq("ELIGIBILITY_RULES_CHANGED"), any(), any(), any(), any(), any());
    }

    @Test
    void periods_mustBeValidAndMustNotOverlap() {
        var owner = Fixtures.staff(Roles.CAFE_MANAGER);
        Instant a = clock.instant();
        assertEquals(ErrorCode.VALIDATION_ERROR, code(() -> service.createPeriod(owner,
                new AdminConfigService.CreatePeriod("P", "S1", a, a.minusSeconds(1)), "ip")));
        when(periods.existsByOpensAtLessThanAndClosesAtGreaterThan(any(), any())).thenReturn(true);
        assertEquals(ErrorCode.CONFLICT, code(() -> service.createPeriod(owner,
                new AdminConfigService.CreatePeriod("P", "S1", a, a.plus(Duration.ofDays(5))), "ip")));
        assertEquals(ErrorCode.FORBIDDEN, code(() -> service.createPeriod(Fixtures.staff(Roles.ICT_ADMIN),
                new AdminConfigService.CreatePeriod("P", "S1", a, a.plus(Duration.ofDays(5))), "ip")));
    }

    @Test
    void closeNow_onlyForAnOpenPeriod() {
        var owner = Fixtures.staff(Roles.CAFE_MANAGER);
        RegistrationPeriod open = new RegistrationPeriod(UUID.randomUUID(), "P", "S", clock.instant().minusSeconds(60), clock.instant().plus(Duration.ofDays(3)), "t", clock.instant());
        when(periods.findById(open.id)).thenReturn(Optional.of(open));
        AdminConfigService.PeriodDto dto = service.closePeriodNow(owner, open.id.toString(), "ip");
        assertFalse(dto.open());
        assertEquals(ErrorCode.INVALID_STATE, code(() -> service.closePeriodNow(owner, open.id.toString(), "ip"))); // already closed
    }
}
