package com.dbu.noncafe.eligibility;

import com.dbu.noncafe.common.RegistrarUnavailableException;
import com.dbu.noncafe.integration.registrar.RegistrarClient;
import com.dbu.noncafe.integration.registrar.RegistrarStudent;
import com.dbu.noncafe.registration.RegistrationRepository;
import com.dbu.noncafe.registration.RegistrationStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Eligibility = Registrar facts + configurable rules + registration period + existing applications.
 * Being logged in does NOT make a student eligible, and eligible does NOT mean approved.
 * No DBU rule is hard-coded: allowed statuses/years live in the eligibility_rules table.
 */
@Service
public class EligibilityService {
    private static final Logger log = LoggerFactory.getLogger(EligibilityService.class);
    static final List<RegistrationStatus> ACTIVE = List.of(
            RegistrationStatus.PENDING, RegistrationStatus.CORRECTION_REQUIRED, RegistrationStatus.APPROVED);

    private final RegistrarClient registrar;
    private final RegistrationPeriodRepository periods;
    private final EligibilityRulesRepository rulesRepo;
    private final RegistrationRepository registrations;
    private final Clock clock;

    public EligibilityService(RegistrarClient registrar, RegistrationPeriodRepository periods,
                              EligibilityRulesRepository rulesRepo, RegistrationRepository registrations, Clock clock) {
        this.registrar = registrar;
        this.periods = periods;
        this.rulesRepo = rulesRepo;
        this.registrations = registrations;
        this.clock = clock;
    }

    public Optional<RegistrationPeriod> currentPeriod() {
        Instant now = clock.instant();
        return periods.findFirstByOpensAtLessThanEqualAndClosesAtGreaterThanOrderByOpensAtDesc(now, now);
    }

    /** Order matters: outage first (never guess), then "already applied", then period, then the rules. */
    public EligibilityOutcome check(String studentId) {
        RegistrarStudent student;
        try {
            Optional<RegistrarStudent> found = registrar.findByStudentId(studentId);
            if (found.isEmpty()) {
                return EligibilityOutcome.notEligible("STUDENT_NOT_FOUND", "Your student record could not be found.", null);
            }
            student = found.get();
        } catch (RegistrarUnavailableException e) {
            log.warn("Eligibility unavailable: registrar down");
            return EligibilityOutcome.of(EligibilityOutcome.Status.UNAVAILABLE);
        }

        Optional<RegistrationPeriod> period = currentPeriod();
        if (period.isPresent() && registrations.existsByStudentIdAndPeriodIdAndStatusIn(studentId, period.get().id, ACTIVE)) {
            return new EligibilityOutcome(EligibilityOutcome.Status.EXISTING_APPLICATION, null, null, student, period.get());
        }
        if (period.isEmpty()) {
            return new EligibilityOutcome(EligibilityOutcome.Status.PERIOD_CLOSED, null, null, student, null);
        }

        EligibilityRules rules = rulesRepo.findById(1).orElseGet(EligibilityRules::new);
        List<String> statuses = rules.academicStatuses();
        if (statuses.isEmpty()) {
            return EligibilityOutcome.notEligible("RULES_NOT_CONFIGURED",
                    "Eligibility rules have not been configured yet. Please contact the cafeteria office.", student);
        }
        if (!statuses.contains(upper(student.academicStatus()))) {
            return EligibilityOutcome.notEligible("ACADEMIC_STATUS",
                    "Your academic status does not currently qualify for non-cafe registration.", student);
        }
        List<String> regStatuses = rules.registrationStatuses();
        if (!regStatuses.isEmpty() && !regStatuses.contains(upper(student.registrationStatus()))) {
            return EligibilityOutcome.notEligible("REGISTRATION_STATUS",
                    "You are not registered for the current semester.", student);
        }
        Integer year = student.academicYear();
        if ((rules.minAcademicYear != null || rules.maxAcademicYear != null)
                && (year == null || (rules.minAcademicYear != null && year < rules.minAcademicYear)
                || (rules.maxAcademicYear != null && year > rules.maxAcademicYear))) {
            return EligibilityOutcome.notEligible("ACADEMIC_YEAR",
                    "Your academic year does not currently qualify.", student);
        }
        return new EligibilityOutcome(EligibilityOutcome.Status.ELIGIBLE, null, null, student, period.get());
    }

    private static String upper(String s) {
        return s == null ? "" : s.trim().toUpperCase(Locale.ROOT);
    }
}
