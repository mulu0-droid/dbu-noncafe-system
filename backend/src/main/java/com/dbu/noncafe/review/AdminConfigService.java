package com.dbu.noncafe.review;

import com.dbu.noncafe.audit.AuditService;
import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.ErrorCode;
import com.dbu.noncafe.eligibility.EligibilityRules;
import com.dbu.noncafe.eligibility.EligibilityRulesRepository;
import com.dbu.noncafe.eligibility.RegistrationPeriod;
import com.dbu.noncafe.eligibility.RegistrationPeriodRepository;
import com.dbu.noncafe.security.Roles;
import com.dbu.noncafe.security.StaffPrincipal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registration periods and eligibility rules: business configuration. DBU has not confirmed the rules, so nothing is
 * hard-coded; the policy owner (provisionally CAFE_MANAGER) edits them here. ICT_ADMIN may read but not change.
 */
@Service
public class AdminConfigService {
    public record PeriodDto(String id, String name, String semesterLabel, Instant opensAt, Instant closesAt, boolean open) {}

    public record RulesDto(List<String> allowedAcademicStatuses, List<String> allowedRegistrationStatuses,
                           Integer minAcademicYear, Integer maxAcademicYear, int version, String updatedBy, Instant updatedAt) {}

    public record CreatePeriod(String name, String semesterLabel, Instant opensAt, Instant closesAt) {}

    public record UpdateRules(List<String> allowedAcademicStatuses, List<String> allowedRegistrationStatuses,
                              Integer minAcademicYear, Integer maxAcademicYear) {}

    private final RegistrationPeriodRepository periods;
    private final EligibilityRulesRepository rulesRepo;
    private final AuditService audit;
    private final Clock clock;

    public AdminConfigService(RegistrationPeriodRepository periods, EligibilityRulesRepository rulesRepo, AuditService audit, Clock clock) {
        this.periods = periods;
        this.rulesRepo = rulesRepo;
        this.audit = audit;
        this.clock = clock;
    }

    private static void requireReader(StaffPrincipal a) {
        if (!a.hasRole(Roles.CAFE_MANAGER, Roles.ICT_ADMIN)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
    }

    private static void requireOwner(StaffPrincipal a) {
        if (!a.hasRole(Roles.CAFE_MANAGER)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
    }

    @Transactional(readOnly = true)
    public List<PeriodDto> listPeriods(StaffPrincipal actor) {
        requireReader(actor);
        Instant now = clock.instant();
        return periods.findAllByOrderByOpensAtDesc().stream().map(p -> dto(p, now)).toList();
    }

    @Transactional
    public PeriodDto createPeriod(StaffPrincipal actor, CreatePeriod req, String ip) {
        requireOwner(actor);
        if (req.name() == null || req.name().isBlank() || req.semesterLabel() == null || req.semesterLabel().isBlank()
                || req.opensAt() == null || req.closesAt() == null || !req.closesAt().isAfter(req.opensAt())) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Name, semester and a valid opening/closing time are required.");
        }
        if (periods.existsByOpensAtLessThanAndClosesAtGreaterThan(req.closesAt(), req.opensAt())) {
            throw new ApiException(ErrorCode.CONFLICT, "This period overlaps an existing registration period.");
        }
        Instant now = clock.instant();
        RegistrationPeriod p = periods.save(new RegistrationPeriod(UUID.randomUUID(), req.name().trim(),
                req.semesterLabel().trim(), req.opensAt(), req.closesAt(), actor.username(), now));
        audit.record("STAFF", actor.username(), "PERIOD_CREATED", "SUCCESS", p.name + " " + p.opensAt + " - " + p.closesAt, ip, "CONFIG", p.id.toString());
        return dto(p, now);
    }

    @Transactional
    public PeriodDto closePeriodNow(StaffPrincipal actor, String id, String ip) {
        requireOwner(actor);
        RegistrationPeriod p = periods.findById(parse(id)).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        Instant now = clock.instant();
        if (!p.isOpenAt(now)) {
            throw new ApiException(ErrorCode.INVALID_STATE, "Only a currently open period can be closed.");
        }
        p.closesAt = now;
        audit.record("STAFF", actor.username(), "PERIOD_CLOSED", "SUCCESS", p.name, ip, "CONFIG", p.id.toString());
        return dto(p, now);
    }

    @Transactional(readOnly = true)
    public RulesDto rules(StaffPrincipal actor) {
        requireReader(actor);
        return toDto(rulesRepo.findById(1).orElseGet(EligibilityRules::new));
    }

    @Transactional
    public RulesDto updateRules(StaffPrincipal actor, UpdateRules req, String ip) {
        requireOwner(actor);
        if ((req.minAcademicYear() != null && req.minAcademicYear() < 1)
                || (req.maxAcademicYear() != null && req.minAcademicYear() != null && req.maxAcademicYear() < req.minAcademicYear())) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Invalid academic year range.");
        }
        EligibilityRules r = rulesRepo.findById(1).orElseGet(EligibilityRules::new);
        r.id = 1;
        r.allowedAcademicStatuses = join(req.allowedAcademicStatuses());
        r.allowedRegistrationStatuses = join(req.allowedRegistrationStatuses());
        r.minAcademicYear = req.minAcademicYear();
        r.maxAcademicYear = req.maxAcademicYear();
        r.version = r.version + 1;
        r.updatedBy = actor.username();
        r.updatedAt = clock.instant();
        rulesRepo.save(r);
        audit.record("STAFF", actor.username(), "ELIGIBILITY_RULES_CHANGED", "SUCCESS",
                "statuses=" + r.allowedAcademicStatuses + " registration=" + r.allowedRegistrationStatuses
                        + " years=" + r.minAcademicYear + ".." + r.maxAcademicYear, ip, "CONFIG", "rules-v" + r.version);
        return toDto(r);
    }

    private static String join(List<String> values) {
        if (values == null) {
            return "";
        }
        return String.join(",", values.stream().map(v -> v.trim().toUpperCase(Locale.ROOT)).filter(v -> !v.isEmpty()).distinct().toList());
    }

    private static RulesDto toDto(EligibilityRules r) {
        return new RulesDto(r.academicStatuses(), r.registrationStatuses(), r.minAcademicYear, r.maxAcademicYear,
                r.version, r.updatedBy, r.updatedAt);
    }

    private static PeriodDto dto(RegistrationPeriod p, Instant now) {
        return new PeriodDto(p.id.toString(), p.name, p.semesterLabel, p.opensAt, p.closesAt, p.isOpenAt(now));
    }

    private static UUID parse(String id) {
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            throw new ApiException(ErrorCode.NOT_FOUND);
        }
    }
}
