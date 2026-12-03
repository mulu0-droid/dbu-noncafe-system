package com.dbu.noncafe.report;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.dbu.noncafe.audit.AuditService;
import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.ErrorCode;
import com.dbu.noncafe.config.AppProperties;
import com.dbu.noncafe.crypto.FieldCipher;
import com.dbu.noncafe.eligibility.RegistrationPeriod;
import com.dbu.noncafe.eligibility.RegistrationPeriodRepository;
import com.dbu.noncafe.registration.Registration;
import com.dbu.noncafe.registration.RegistrationRepository;
import com.dbu.noncafe.registration.RegistrationStatus;
import com.dbu.noncafe.security.Roles;
import com.dbu.noncafe.security.StaffPrincipal;
import com.dbu.noncafe.support.Fixtures;
import com.dbu.noncafe.support.MutableClock;
import com.dbu.noncafe.support.TestProps;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {
    @Mock FinanceReportRepository reports;
    @Mock FinanceReportRowRepository rows;
    @Mock RegistrationRepository registrations;
    @Mock RegistrationPeriodRepository periods;
    @Mock AuditService audit;

    private final MutableClock clock = new MutableClock(Instant.parse("2026-03-01T10:00:00Z"));
    private final AppProperties props = TestProps.props();
    private final FieldCipher cipher = new FieldCipher(props);
    private final StaffPrincipal manager = Fixtures.staff(Roles.CAFE_MANAGER);
    private final StaffPrincipal finance = Fixtures.staff(Roles.FINANCE_EMPLOYEE);
    private final StaffPrincipal employee = Fixtures.staff(Roles.CAFE_EMPLOYEE);
    private final StaffPrincipal ict = Fixtures.staff(Roles.ICT_ADMIN);
    private ReportService service;
    private FinanceReport report;
    private Registration r1;
    private Registration r2;

    @BeforeEach
    void setUp() {
        service = new ReportService(reports, rows, registrations, periods, cipher, audit, props, clock);
        r1 = Fixtures.registration(cipher, RegistrationStatus.APPROVED, clock.instant());
        r1.reference = "NC-2026-000001";
        r1.studentName = "=HYPERLINK(\"http://evil\")"; // formula-injection attempt in a name
        r2 = Fixtures.registration(cipher, RegistrationStatus.APPROVED, clock.instant());
        r2.reference = "NC-2026-000002";
        r2.studentId = "DEMO0002";
        r2.periodId = r1.periodId;
        r2.bankAccountEnc = cipher.encryptString("1000555566667", r2.id.toString());
        r2.bankLast4 = "6667";
        report = new FinanceReport();
        report.id = UUID.randomUUID();
        report.periodId = r1.periodId;
        report.generatedBy = "demo.cafe_manager";
        report.generatedAt = clock.instant();
        report.rowCount = 2;
        report.status = FinanceReport.SUBMITTED;
    }

    private void wireReport() {
        FinanceReportRow a = new FinanceReportRow(); a.reportId = report.id; a.registrationId = r1.id; a.rowNo = 1;
        FinanceReportRow b = new FinanceReportRow(); b.reportId = report.id; b.registrationId = r2.id; b.rowNo = 2;
        lenient().when(reports.findById(report.id)).thenReturn(Optional.of(report));
        lenient().when(rows.findByReportIdOrderByRowNo(report.id)).thenReturn(List.of(a, b));
        lenient().when(registrations.findAllById(any())).thenReturn(List.of(r2, r1)); // deliberately unordered: row_no decides
        lenient().when(periods.findById(report.periodId)).thenReturn(Optional.of(
                new RegistrationPeriod(report.periodId, "DEMO Semester", "S1", clock.instant(), clock.instant().plusSeconds(60), "t", clock.instant())));
    }

    private List<List<String>> excelRows(byte[] xlsx) throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            Sheet sheet = wb.getSheetAt(0);
            List<List<String>> out = new ArrayList<>();
            for (int i = 5; i <= sheet.getLastRowNum(); i++) { // 3 meta lines + blank + header, then data
                Row row = sheet.getRow(i);
                List<String> line = new ArrayList<>();
                for (int c = 0; c < row.getLastCellNum(); c++) {
                    line.add(row.getCell(c).getStringCellValue());
                }
                out.add(line);
            }
            return out;
        }
    }

    @Test
    void excelAndPdf_containExactlyTheSameRowsInTheSameOrder() throws Exception {
        wireReport();
        ReportTable table = service.table(report, true);
        assertEquals(2, table.rows().size());
        assertEquals("NC-2026-000001", table.rows().get(0).get(0)); // row_no order, not repository order

        byte[] xlsx = service.excel(manager, report.id.toString(), "ip").bytes();
        List<List<String>> fromExcel = excelRows(xlsx);
        assertEquals(2, fromExcel.size());
        for (int i = 0; i < 2; i++) {
            for (int c = 0; c < table.headers().size(); c++) {
                assertEquals(ReportExporters.safe(table.rows().get(i).get(c)), fromExcel.get(i).get(c));
            }
        }

        byte[] pdf = service.pdf(manager, report.id.toString(), "ip").bytes();
        assertTrue(new String(pdf, 0, 5, java.nio.charset.StandardCharsets.ISO_8859_1).startsWith("%PDF"));
        String text = new PdfTextExtractor(new PdfReader(pdf)).getTextFromPage(1);
        for (List<String> row : table.rows()) {
            for (String v : row) {
                assertTrue(text.contains(v.trim()), "PDF is missing: " + v);
            }
        }
        assertTrue(text.contains("1000123456789") && text.contains("1000555566667")); // full account numbers in the exports
    }

    @Test
    void formulaInjectionIsNeutralisedInExcel() throws Exception {
        wireReport();
        List<List<String>> fromExcel = excelRows(service.excel(manager, report.id.toString(), "ip").bytes());
        assertTrue(fromExcel.get(0).get(2).startsWith("'="));
        assertEquals("'=x", ReportExporters.safe("=x"));
        assertEquals("'-1", ReportExporters.safe("-1"));
        assertEquals("plain", ReportExporters.safe("plain"));
    }

    @Test
    void onScreenPreviewMasksPhoneAndBankNumbers() {
        wireReport();
        ReportService.ReportDetail d = service.get(manager, report.id.toString());
        String all = d.previewRows().toString();
        assertFalse(all.contains("1000123456789"));
        assertFalse(all.contains("0912345678"));
        assertTrue(all.contains("*********6789"));
    }

    @Test
    void generate_isManagerOnly_freezesTheApprovedSet() {
        UUID pid = r1.periodId;
        when(periods.findById(pid)).thenReturn(Optional.of(new RegistrationPeriod(pid, "DEMO Semester", "S1", clock.instant(), clock.instant().plusSeconds(60), "t", clock.instant())));
        when(registrations.findByPeriodIdAndStatusOrderByReference(pid, RegistrationStatus.APPROVED)).thenReturn(List.of(r1, r2));

        ReportService.ReportDto dto = service.generate(manager, pid.toString(), "ip");

        assertEquals(2, dto.rowCount());
        assertEquals("GENERATED", dto.status());
        verify(rows).saveAll(any());
        for (StaffPrincipal other : List.of(employee, finance, ict)) {
            assertEquals(ErrorCode.FORBIDDEN, assertThrows(ApiException.class, () -> service.generate(other, pid.toString(), "ip")).getCode());
        }
    }

    @Test
    void generate_refusesAnEmptyReport() {
        UUID pid = r1.periodId;
        when(periods.findById(pid)).thenReturn(Optional.of(new RegistrationPeriod(pid, "P", "S", clock.instant(), clock.instant().plusSeconds(60), "t", clock.instant())));
        when(registrations.findByPeriodIdAndStatusOrderByReference(pid, RegistrationStatus.APPROVED)).thenReturn(List.of());
        assertEquals(ErrorCode.INVALID_STATE, assertThrows(ApiException.class, () -> service.generate(manager, pid.toString(), "ip")).getCode());
    }

    @Test
    void finance_seesSubmittedReportsOnly_andOnlyWhenEnabled() {
        wireReport();
        assertDoesNotThrow(() -> service.excel(finance, report.id.toString(), "ip"));
        report.status = FinanceReport.GENERATED;
        assertEquals(ErrorCode.NOT_FOUND, assertThrows(ApiException.class, () -> service.get(finance, report.id.toString())).getCode());

        ReportService off = new ReportService(reports, rows, registrations, periods, cipher, audit, TestProps.withFinance(props, false), clock);
        assertEquals(ErrorCode.FEATURE_DISABLED, assertThrows(ApiException.class, () -> off.list(finance)).getCode());
        assertEquals(ErrorCode.FORBIDDEN, assertThrows(ApiException.class, () -> service.list(employee)).getCode());
        assertEquals(ErrorCode.FORBIDDEN, assertThrows(ApiException.class, () -> service.list(ict)).getCode());
    }

    @Test
    void submit_isManagerOnly_andOnlyOnce() {
        wireReport();
        report.status = FinanceReport.GENERATED;
        assertEquals(ErrorCode.FORBIDDEN, assertThrows(ApiException.class, () -> service.submit(employee, report.id.toString(), "n", "ip")).getCode());
        ReportService.ReportDto dto = service.submit(manager, report.id.toString(), "sent by email", "ip");
        assertEquals("SUBMITTED", dto.status());
        assertEquals(ErrorCode.INVALID_STATE, assertThrows(ApiException.class, () -> service.submit(manager, report.id.toString(), "x", "ip")).getCode());
    }

    @Test
    void unknownConfiguredColumn_failsAtStartup() {
        AppProperties p = TestProps.props();
        AppProperties bad = new AppProperties(p.registrar(), p.email(), p.otp(), p.security(), p.cafe(), p.finance(), p.uploads(),
                p.crypto(), new AppProperties.Reports(List.of("reference", "password")), p.redis());
        assertThrows(IllegalStateException.class, () -> new ReportService(reports, rows, registrations, periods, cipher, audit, bad, clock));
    }
}
