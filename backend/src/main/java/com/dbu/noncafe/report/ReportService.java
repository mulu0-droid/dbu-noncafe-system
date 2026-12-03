package com.dbu.noncafe.report;

import com.dbu.noncafe.audit.AuditService;
import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.ErrorCode;
import com.dbu.noncafe.config.AppProperties;
import com.dbu.noncafe.crypto.FieldCipher;
import com.dbu.noncafe.eligibility.RegistrationPeriod;
import com.dbu.noncafe.eligibility.RegistrationPeriodRepository;
import com.dbu.noncafe.registration.Registration;
import com.dbu.noncafe.registration.RegistrationRepository;
import com.dbu.noncafe.registration.RegistrationRules;
import com.dbu.noncafe.registration.RegistrationStatus;
import com.dbu.noncafe.security.Roles;
import com.dbu.noncafe.security.StaffPrincipal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Semester Finance reports. The manager generates a report (the set of APPROVED applications is frozen), then exports it as
 * Excel or PDF (same table, so identical content) and marks it submitted. Finance's real format is unconfirmed, so the
 * columns come from configuration (app.reports.columns). Finance gets read access to SUBMITTED reports only, and only
 * if app.finance.access-enabled=true.
 */
@Service
public class ReportService {
    public record ReportDto(String id, String periodId, String periodName, String generatedBy, Instant generatedAt,
                            int rowCount, String status, String submittedBy, Instant submittedAt, String note) {}

    public record ReportDetail(ReportDto report, List<String> headers, List<List<String>> previewRows) {}

    public record FileContent(byte[] bytes, String contentType, String filename) {}

    private static final Map<String, String> HEADERS = Map.ofEntries(
            Map.entry("reference", "Reference"), Map.entry("studentId", "Student ID"), Map.entry("fullName", "Full name"),
            Map.entry("department", "Department"), Map.entry("faculty", "Faculty"), Map.entry("academicYear", "Year"),
            Map.entry("network", "Network"), Map.entry("phone", "Phone"), Map.entry("bankAccount", "CBE account"),
            Map.entry("bankLast4", "Account (last 4)"), Map.entry("bankVerification", "Bank verification"),
            Map.entry("approvedAt", "Approved at"), Map.entry("decidedBy", "Approved by"));

    private final FinanceReportRepository reports;
    private final FinanceReportRowRepository rows;
    private final RegistrationRepository registrations;
    private final RegistrationPeriodRepository periods;
    private final FieldCipher cipher;
    private final AuditService audit;
    private final AppProperties props;
    private final Clock clock;
    private final List<String> columns;

    public ReportService(FinanceReportRepository reports, FinanceReportRowRepository rows, RegistrationRepository registrations,
                         RegistrationPeriodRepository periods, FieldCipher cipher, AuditService audit, AppProperties props, Clock clock) {
        this.reports = reports;
        this.rows = rows;
        this.registrations = registrations;
        this.periods = periods;
        this.cipher = cipher;
        this.audit = audit;
        this.props = props;
        this.clock = clock;
        this.columns = props.reports().columns().stream().map(String::trim).filter(s -> !s.isEmpty()).toList();
        for (String c : columns) {
            if (!HEADERS.containsKey(c)) {
                throw new IllegalStateException("Unknown report column '" + c + "'. Allowed: " + HEADERS.keySet());
            }
        }
        if (columns.isEmpty()) {
            throw new IllegalStateException("REPORT_COLUMNS must list at least one column");
        }
    }

    @Transactional
    public ReportDto generate(StaffPrincipal actor, String periodId, String ip) {
        requireManager(actor);
        UUID pid = uuid(periodId);
        RegistrationPeriod period = periods.findById(pid).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        List<Registration> approved = registrations.findByPeriodIdAndStatusOrderByReference(pid, RegistrationStatus.APPROVED);
        if (approved.isEmpty()) {
            throw new ApiException(ErrorCode.INVALID_STATE, "There are no approved applications in this period.");
        }
        FinanceReport r = new FinanceReport();
        r.id = UUID.randomUUID();
        r.periodId = pid;
        r.generatedBy = actor.username();
        r.generatedAt = clock.instant();
        r.rowCount = approved.size();
        r.status = FinanceReport.GENERATED;
        reports.save(r);
        int n = 1;
        List<FinanceReportRow> frozen = new ArrayList<>();
        for (Registration reg : approved) {
            FinanceReportRow row = new FinanceReportRow();
            row.reportId = r.id;
            row.registrationId = reg.id;
            row.rowNo = n++;
            frozen.add(row);
        }
        rows.saveAll(frozen);
        audit.record("STAFF", actor.username(), "REPORT_GENERATED", "SUCCESS", period.name + ", " + approved.size() + " rows",
                ip, "REPORT", r.id.toString());
        return dto(r, period.name);
    }

    @Transactional(readOnly = true)
    public List<ReportDto> list(StaffPrincipal actor) {
        requireReader(actor);
        List<FinanceReport> all = actor.hasRole(Roles.CAFE_MANAGER)
                ? reports.findAllByOrderByGeneratedAtDesc() : reports.findByStatusOrderByGeneratedAtDesc(FinanceReport.SUBMITTED);
        return all.stream().map(r -> dto(r, periodName(r.periodId))).toList();
    }

    @Transactional(readOnly = true)
    public ReportDetail get(StaffPrincipal actor, String id) {
        FinanceReport r = loadReadable(actor, id);
        ReportTable preview = table(r, false); // sensitive columns masked on screen
        return new ReportDetail(dto(r, periodName(r.periodId)), preview.headers(),
                preview.rows().subList(0, Math.min(preview.rows().size(), 50)));
    }

    @Transactional(readOnly = true)
    public FileContent excel(StaffPrincipal actor, String id, String ip) {
        FinanceReport r = loadReadable(actor, id);
        byte[] bytes = ReportExporters.xlsx("Approved", meta(r), table(r, true));
        audit.record("STAFF", actor.username(), "REPORT_EXPORTED", "SUCCESS", "excel", ip, "REPORT", r.id.toString());
        return new FileContent(bytes, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", fileName(r) + ".xlsx");
    }

    @Transactional(readOnly = true)
    public FileContent pdf(StaffPrincipal actor, String id, String ip) {
        FinanceReport r = loadReadable(actor, id);
        byte[] bytes = ReportExporters.pdf("Non-Cafe registrations: " + periodName(r.periodId), meta(r), table(r, true));
        audit.record("STAFF", actor.username(), "REPORT_EXPORTED", "SUCCESS", "pdf", ip, "REPORT", r.id.toString());
        return new FileContent(bytes, "application/pdf", fileName(r) + ".pdf");
    }

    @Transactional
    public ReportDto submit(StaffPrincipal actor, String id, String note, String ip) {
        requireManager(actor);
        FinanceReport r = reports.findById(uuid(id)).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        if (!FinanceReport.GENERATED.equals(r.status)) {
            throw new ApiException(ErrorCode.INVALID_STATE, "This report was already submitted.");
        }
        r.status = FinanceReport.SUBMITTED;
        r.submittedBy = actor.username();
        r.submittedAt = clock.instant();
        r.note = note == null ? null : (note.length() > 300 ? note.substring(0, 300) : note);
        audit.record("STAFF", actor.username(), "REPORT_SUBMITTED", "SUCCESS", r.note, ip, "REPORT", r.id.toString());
        return dto(r, periodName(r.periodId));
    }

    // ---------------------------------------------------------------- internals

    /** Package-visible for tests: the table both exports are built from. */
    ReportTable table(FinanceReport report, boolean full) {
        List<UUID> ids = rows.findByReportIdOrderByRowNo(report.id).stream().map(x -> x.registrationId).toList();
        Map<UUID, Registration> byId = new HashMap<>();
        registrations.findAllById(ids).forEach(x -> byId.put(x.id, x));
        List<List<String>> out = new ArrayList<>();
        for (UUID id : ids) {
            Registration reg = byId.get(id);
            List<String> line = new ArrayList<>();
            for (String c : columns) {
                line.add(value(c, reg, full));
            }
            out.add(line);
        }
        return new ReportTable(columns.stream().map(HEADERS::get).toList(), out);
    }

    private String value(String key, Registration r, boolean full) {
        return switch (key) {
            case "reference" -> r.reference;
            case "studentId" -> r.studentId;
            case "fullName" -> r.studentName;
            case "department" -> r.department;
            case "faculty" -> r.faculty;
            case "academicYear" -> r.academicYear == null ? "" : String.valueOf(r.academicYear);
            case "network" -> r.network.name();
            case "phone" -> {
                String p = cipher.decryptString(r.phoneEnc, r.id.toString());
                yield full ? p : RegistrationRules.maskPhone(p);
            }
            case "bankAccount" -> full ? cipher.decryptString(r.bankAccountEnc, r.id.toString()) : RegistrationRules.maskBank(r.bankLast4);
            case "bankLast4" -> r.bankLast4;
            case "bankVerification" -> r.bankVerification.name();
            case "approvedAt" -> r.decidedAt == null ? "" : r.decidedAt.toString();
            case "decidedBy" -> r.decidedBy == null ? "" : r.decidedBy;
            default -> throw new IllegalStateException("Unknown column " + key);
        };
    }

    private List<String> meta(FinanceReport r) {
        String when = DateTimeFormatter.ISO_INSTANT.format(r.generatedAt.atOffset(ZoneOffset.UTC));
        return List.of("Period: " + periodName(r.periodId),
                "Generated by " + r.generatedBy + " at " + when + "   Rows: " + r.rowCount + "   Status: " + r.status,
                "CONFIDENTIAL: contains personal and bank account data. Share only with authorised Finance staff.");
    }

    private String fileName(FinanceReport r) {
        return "non-cafe-report-" + r.id.toString().substring(0, 8);
    }

    private FinanceReport loadReadable(StaffPrincipal actor, String id) {
        requireReader(actor);
        FinanceReport r = reports.findById(uuid(id)).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        if (!actor.hasRole(Roles.CAFE_MANAGER) && !FinanceReport.SUBMITTED.equals(r.status)) {
            throw new ApiException(ErrorCode.NOT_FOUND); // Finance sees submitted reports only
        }
        return r;
    }

    private void requireManager(StaffPrincipal a) {
        if (!a.hasRole(Roles.CAFE_MANAGER)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
    }

    private void requireReader(StaffPrincipal a) {
        if (a.hasRole(Roles.CAFE_MANAGER)) {
            return;
        }
        if (a.hasRole(Roles.FINANCE_EMPLOYEE)) {
            if (!props.finance().accessEnabled()) {
                throw new ApiException(ErrorCode.FEATURE_DISABLED, "Finance access has not been enabled by DBU.");
            }
            return;
        }
        throw new ApiException(ErrorCode.FORBIDDEN);
    }

    private String periodName(UUID periodId) {
        return periods.findById(periodId).map(p -> p.name).orElse("?");
    }

    private static ReportDto dto(FinanceReport r, String periodName) {
        return new ReportDto(r.id.toString(), r.periodId.toString(), periodName, r.generatedBy, r.generatedAt, r.rowCount,
                r.status, r.submittedBy, r.submittedAt, r.note);
    }

    private static UUID uuid(String s) {
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            throw new ApiException(ErrorCode.NOT_FOUND);
        }
    }
}
