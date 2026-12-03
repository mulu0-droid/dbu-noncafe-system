package com.dbu.noncafe.registration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.dbu.noncafe.audit.AuditService;
import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.ErrorCode;
import com.dbu.noncafe.crypto.FieldCipher;
import com.dbu.noncafe.eligibility.EligibilityOutcome;
import com.dbu.noncafe.eligibility.EligibilityService;
import com.dbu.noncafe.eligibility.RegistrationPeriod;
import com.dbu.noncafe.integration.registrar.RegistrarStudent;
import com.dbu.noncafe.notification.NotificationService;
import com.dbu.noncafe.support.Fixtures;
import com.dbu.noncafe.support.MutableClock;
import com.dbu.noncafe.support.TestProps;
import com.dbu.noncafe.terms.TermsService;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.PlatformTransactionManager;

@ExtendWith(MockitoExtension.class)
class RegistrationServiceTest {
    private static final String SID = "DEMO0001";
    @Mock EligibilityService eligibility;
    @Mock TermsService terms;
    @Mock RegistrationRepository registrations;
    @Mock RegistrationDocumentRepository documents;
    @Mock RegistrationHistoryRepository history;
    @Mock NotificationService notifications;
    @Mock AuditService audit;
    @Mock PlatformTransactionManager txManager;

    private final MutableClock clock = new MutableClock(Instant.parse("2026-03-01T10:00:00Z"));
    private final com.dbu.noncafe.config.AppProperties props = TestProps.props();
    private final FieldCipher cipher = new FieldCipher(props);
    private DocumentStorage storage;
    private RegistrationService service;

    private final RegistrarStudent student = new RegistrarStudent(SID, "Selam Tadesse", "Computer Science", "Faculty of Computing", 3, "e@x.invalid", "ACTIVE", "REGISTERED");
    private final RegistrationPeriod period = new RegistrationPeriod(UUID.randomUUID(), "P", "S1", clock.instant().minus(Duration.ofDays(1)), clock.instant().plus(Duration.ofDays(9)), "t", clock.instant());

    @BeforeEach
    void setUp() {
        storage = new DocumentStorage(props, cipher);
        service = new RegistrationService(eligibility, terms, registrations, documents, history, cipher, storage,
                new FileInspector(props), notifications, audit, clock, txManager);
    }

    private SubmitCommand cmd(String network, String phone, String bank, String termsVersion, String key) {
        byte[] pdf = "%PDF-1.4\nx\n%%EOF".getBytes(StandardCharsets.ISO_8859_1);
        return new SubmitCommand(network, phone, bank, termsVersion, key,
                List.of(new MockMultipartFile("documents", "id.pdf", "application/pdf", pdf)));
    }

    private SubmitCommand good() { return cmd("ETHIO_TELECOM", "0912345678", "1000123456789", "1", UUID.randomUUID().toString()); }

    private void eligibleAndTermsOk() {
        when(terms.currentVersionNumber()).thenReturn(Optional.of(1));
        when(eligibility.check(SID)).thenReturn(new EligibilityOutcome(EligibilityOutcome.Status.ELIGIBLE, null, null, student, period));
    }

    private long storedFiles() throws Exception {
        try (Stream<Path> s = Files.list(Path.of(props.uploads().dir()))) {
            return s.filter(p -> p.toString().endsWith(".enc")).count();
        }
    }

    @Test
    void success_createsEncryptedPendingApplication_withHistoryNotificationAndAudit() {
        eligibleAndTermsOk();
        when(registrations.nextReferenceNumber()).thenReturn(7L);

        RegistrationService.Outcome o = service.submit(SID, good(), "1.2.3.4");

        assertFalse(o.replayed());
        assertEquals("NC-2026-000007", o.result().reference());
        assertEquals("FINANCE_REVIEW", o.result().bankVerification()); // no automatic bank check exists: never fake VERIFIED
        ArgumentCaptor<Registration> saved = ArgumentCaptor.forClass(Registration.class);
        verify(registrations).saveAndFlush(saved.capture());
        Registration r = saved.getValue();
        assertEquals(RegistrationStatus.PENDING, r.status);
        assertEquals(CafeAccessStatus.ALLOWED, r.cafeAccessStatus);
        assertEquals("Selam Tadesse", r.studentName);
        assertNotEquals("0912345678", r.phoneEnc);
        assertNotEquals("1000123456789", r.bankAccountEnc);
        assertEquals("6789", r.bankLast4);
        assertEquals("1000123456789", cipher.decryptString(r.bankAccountEnc, r.id.toString()));
        verify(documents).save(any(RegistrationDocument.class));
        verify(history).save(any(RegistrationHistory.class));
        verify(notifications).notify(SID, NotificationService.SUBMITTED, "NC-2026-000007");
        verify(audit).record(eq("STUDENT"), eq(SID), eq("REGISTRATION_SUBMITTED"), eq("SUCCESS"), any(), any(), eq("REGISTRATION"), eq("NC-2026-000007"));
    }

    @Test
    void sameIdempotencyKey_returnsTheFirstResult_andCreatesNothing() {
        Registration existing = Fixtures.registration(cipher, RegistrationStatus.PENDING, clock.instant());
        when(registrations.findByStudentIdAndIdempotencyKey(SID, "key-12345678")).thenReturn(Optional.of(existing));

        RegistrationService.Outcome o = service.submit(SID, cmd("ETHIO_TELECOM", "0912345678", "1000123456789", "1", "key-12345678"), "ip");

        assertTrue(o.replayed());
        assertEquals(existing.reference, o.result().reference());
        verifyNoInteractions(eligibility);
        verify(registrations, never()).saveAndFlush(any());
    }

    @Test
    void invalidFields_areRejectedWithTheFrontendsErrorCodes() {
        assertEquals(ErrorCode.NETWORK_INVALID, codeOf(cmd("X", "0912345678", "1000123456789", "1", "key-12345678")));
        assertEquals(ErrorCode.PHONE_INVALID, codeOf(cmd("SAFARICOM", "0912345678", "1000123456789", "1", "key-12345678")));
        assertEquals(ErrorCode.BANK_INVALID, codeOf(cmd("ETHIO_TELECOM", "0912345678", "999", "1", "key-12345678")));
        assertEquals(ErrorCode.TERMS_REQUIRED, codeOf(cmd("ETHIO_TELECOM", "0912345678", "1000123456789", "", "key-12345678")));
        assertEquals(ErrorCode.VALIDATION_ERROR, codeOf(cmd("ETHIO_TELECOM", "0912345678", "1000123456789", "1", "bad key")));
    }

    private ErrorCode codeOf(SubmitCommand c) {
        return assertThrows(ApiException.class, () -> service.submit(SID, c, "ip")).getCode();
    }

    @Test
    void outdatedTerms_areRejected() {
        when(terms.currentVersionNumber()).thenReturn(Optional.of(2));
        assertEquals(ErrorCode.TERMS_OUTDATED, codeOf(good()));
    }

    @Test
    void eligibilityIsCheckedAgainOnSubmit_notTrustedFromTheBrowser() {
        when(terms.currentVersionNumber()).thenReturn(Optional.of(1));
        for (var pair : List.of(
                new Object[]{EligibilityOutcome.Status.PERIOD_CLOSED, ErrorCode.PERIOD_CLOSED},
                new Object[]{EligibilityOutcome.Status.EXISTING_APPLICATION, ErrorCode.DUPLICATE},
                new Object[]{EligibilityOutcome.Status.UNAVAILABLE, ErrorCode.REGISTRAR_UNAVAILABLE},
                new Object[]{EligibilityOutcome.Status.NOT_ELIGIBLE, ErrorCode.STUDENT_INELIGIBLE})) {
            when(eligibility.check(SID)).thenReturn(new EligibilityOutcome((EligibilityOutcome.Status) pair[0], null, null, student, period));
            assertEquals(pair[1], codeOf(good()));
        }
        verify(registrations, never()).saveAndFlush(any());
    }

    @Test
    void concurrentDuplicate_becomesDUPLICATE_andLeavesNoOrphanFiles() throws Exception {
        eligibleAndTermsOk();
        when(registrations.nextReferenceNumber()).thenReturn(8L);
        when(registrations.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uq_one_active_registration"));
        long before = storedFiles();

        assertEquals(ErrorCode.DUPLICATE, codeOf(good()));

        assertEquals(before, storedFiles()); // the encrypted upload was deleted again
    }

    @Test
    void resubmit_onlyWhenCorrectionWasRequested_andReturnsToPending() {
        Registration r = Fixtures.registration(cipher, RegistrationStatus.CORRECTION_REQUIRED, clock.instant());
        when(registrations.findFirstByStudentIdOrderBySubmittedAtDesc(SID)).thenReturn(Optional.of(r));
        when(registrations.findById(r.id)).thenReturn(Optional.of(r));
        when(terms.currentVersionNumber()).thenReturn(Optional.of(1));

        SubmitResultDto res = service.resubmit(SID, cmd("SAFARICOM", "0712345678", "1000987654321", "1", null), "ip");

        assertEquals(r.reference, res.reference());
        assertEquals(RegistrationStatus.PENDING, r.status);
        assertEquals(Network.SAFARICOM, r.network);
        assertEquals("4321", r.bankLast4);

        Registration pending = Fixtures.registration(cipher, RegistrationStatus.PENDING, clock.instant());
        when(registrations.findFirstByStudentIdOrderBySubmittedAtDesc(SID)).thenReturn(Optional.of(pending));
        assertEquals(ErrorCode.INVALID_STATE, assertThrows(ApiException.class,
                () -> service.resubmit(SID, cmd("SAFARICOM", "0712345678", "1000987654321", "1", null), "ip")).getCode());
    }
}
