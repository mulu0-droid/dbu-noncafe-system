package com.dbu.noncafe.eligibility;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.dbu.noncafe.common.RegistrarUnavailableException;
import com.dbu.noncafe.integration.registrar.RegistrarClient;
import com.dbu.noncafe.integration.registrar.RegistrarStudent;
import com.dbu.noncafe.registration.RegistrationRepository;
import com.dbu.noncafe.support.MutableClock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EligibilityServiceTest {
    private static final String SID = "DEMO0001";
    @Mock RegistrarClient registrar;
    @Mock RegistrationPeriodRepository periods;
    @Mock EligibilityRulesRepository rulesRepo;
    @Mock RegistrationRepository registrations;

    private final MutableClock clock = new MutableClock(Instant.parse("2026-03-01T10:00:00Z"));
    private final RegistrationPeriod open = new RegistrationPeriod(UUID.randomUUID(), "P", "S1",
            clock.instant().minus(Duration.ofDays(1)), clock.instant().plus(Duration.ofDays(5)), "t", clock.instant());
    private EligibilityService service;

    private RegistrarStudent student(String status, String reg, Integer year) {
        return new RegistrarStudent(SID, "Selam", "CS", "Computing", year, "e@x.invalid", status, reg);
    }

    private EligibilityRules rules(String statuses, String regStatuses, Integer min, Integer max) {
        EligibilityRules r = new EligibilityRules();
        r.allowedAcademicStatuses = statuses;
        r.allowedRegistrationStatuses = regStatuses;
        r.minAcademicYear = min;
        r.maxAcademicYear = max;
        return r;
    }

    @BeforeEach
    void setUp() {
        service = new EligibilityService(registrar, periods, rulesRepo, registrations, clock);
    }

    private void periodOpen(boolean isOpen) {
        when(periods.findFirstByOpensAtLessThanEqualAndClosesAtGreaterThanOrderByOpensAtDesc(any(), any()))
                .thenReturn(isOpen ? Optional.of(open) : Optional.empty());
    }

    @Test
    void eligible_whenAllConfiguredRulesPass() {
        when(registrar.findByStudentId(SID)).thenReturn(Optional.of(student("ACTIVE", "REGISTERED", 3)));
        periodOpen(true);
        when(registrations.existsByStudentIdAndPeriodIdAndStatusIn(any(), any(), any())).thenReturn(false);
        when(rulesRepo.findById(1)).thenReturn(Optional.of(rules("ACTIVE", "REGISTERED", 1, 5)));
        assertEquals(EligibilityOutcome.Status.ELIGIBLE, service.check(SID).status());
    }

    @Test
    void registrarOutage_isUnavailable_neverAGuess() {
        when(registrar.findByStudentId(SID)).thenThrow(new RegistrarUnavailableException("down"));
        assertEquals(EligibilityOutcome.Status.UNAVAILABLE, service.check(SID).status());
    }

    @Test
    void noOpenPeriod_isPeriodClosed() {
        when(registrar.findByStudentId(SID)).thenReturn(Optional.of(student("ACTIVE", "REGISTERED", 3)));
        periodOpen(false);
        assertEquals(EligibilityOutcome.Status.PERIOD_CLOSED, service.check(SID).status());
    }

    @Test
    void existingActiveApplication_winsOverEverythingElse() {
        when(registrar.findByStudentId(SID)).thenReturn(Optional.of(student("DISMISSED", "REGISTERED", 3)));
        periodOpen(true);
        when(registrations.existsByStudentIdAndPeriodIdAndStatusIn(any(), any(), any())).thenReturn(true);
        assertEquals(EligibilityOutcome.Status.EXISTING_APPLICATION, service.check(SID).status());
    }

    @Test
    void emptyRules_meansNobodyIsEligibleYet() {
        when(registrar.findByStudentId(SID)).thenReturn(Optional.of(student("ACTIVE", "REGISTERED", 3)));
        periodOpen(true);
        when(rulesRepo.findById(1)).thenReturn(Optional.of(rules("", "", null, null)));
        EligibilityOutcome o = service.check(SID);
        assertEquals(EligibilityOutcome.Status.NOT_ELIGIBLE, o.status());
        assertEquals("RULES_NOT_CONFIGURED", o.reasonCode());
    }

    @Test
    void ruleViolations_giveFixedReasonsAndCodes() {
        when(registrar.findByStudentId(SID)).thenReturn(Optional.of(student("DISMISSED", "REGISTERED", 3)));
        periodOpen(true);
        when(rulesRepo.findById(1)).thenReturn(Optional.of(rules("ACTIVE", "", null, null)));
        assertEquals("ACADEMIC_STATUS", service.check(SID).reasonCode());

        when(registrar.findByStudentId(SID)).thenReturn(Optional.of(student("ACTIVE", "NOT_REGISTERED", 3)));
        when(rulesRepo.findById(1)).thenReturn(Optional.of(rules("ACTIVE", "REGISTERED", null, null)));
        assertEquals("REGISTRATION_STATUS", service.check(SID).reasonCode());

        when(registrar.findByStudentId(SID)).thenReturn(Optional.of(student("ACTIVE", "REGISTERED", 5)));
        when(rulesRepo.findById(1)).thenReturn(Optional.of(rules("ACTIVE", "", 1, 4)));
        assertEquals("ACADEMIC_YEAR", service.check(SID).reasonCode());
    }

    @Test
    void unknownStudent_isNotEligible() {
        when(registrar.findByStudentId(SID)).thenReturn(Optional.empty());
        assertEquals("STUDENT_NOT_FOUND", service.check(SID).reasonCode());
    }
}
