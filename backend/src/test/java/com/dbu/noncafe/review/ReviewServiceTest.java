package com.dbu.noncafe.review;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.dbu.noncafe.audit.AuditService;
import com.dbu.noncafe.cafe.CafeSyncJob;
import com.dbu.noncafe.cafe.CafeSyncJobRepository;
import com.dbu.noncafe.cafe.CafeSyncService;
import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.ErrorCode;
import com.dbu.noncafe.config.AppProperties;
import com.dbu.noncafe.crypto.FieldCipher;
import com.dbu.noncafe.notification.NotificationService;
import com.dbu.noncafe.registration.*;
import com.dbu.noncafe.security.Roles;
import com.dbu.noncafe.security.StaffPrincipal;
import com.dbu.noncafe.staff.ApprovalDelegation;
import com.dbu.noncafe.staff.DelegationService;
import com.dbu.noncafe.support.Fixtures;
import com.dbu.noncafe.support.MutableClock;
import com.dbu.noncafe.support.TestProps;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;

/** The role matrix at service level: these checks hold no matter what the frontend shows or the route rules say. */
@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {
    @Mock RegistrationRepository registrations;
    @Mock RegistrationDocumentRepository documents;
    @Mock RegistrationHistoryRepository history;
    @Mock CafeSyncJobRepository jobs;
    @Mock CafeSyncService cafeSync;
    @Mock DelegationService delegations;
    @Mock NotificationService notifications;
    @Mock AuditService audit;
    @Mock PlatformTransactionManager txManager;

    private final MutableClock clock = new MutableClock(Instant.parse("2026-03-01T10:00:00Z"));
    private final AppProperties props = TestProps.props(); // finance access enabled
    private final FieldCipher cipher = new FieldCipher(props);
    private final StaffPrincipal employee = Fixtures.staff(Roles.CAFE_EMPLOYEE);
    private final StaffPrincipal manager = Fixtures.staff(Roles.CAFE_MANAGER);
    private final StaffPrincipal finance = Fixtures.staff(Roles.FINANCE_EMPLOYEE);
    private final StaffPrincipal ict = Fixtures.staff(Roles.ICT_ADMIN);
    private ReviewService service;
    private DocumentStorage storage;

    @BeforeEach
    void setUp() {
        storage = new DocumentStorage(props, cipher);
        service = build(props);
    }

    private ReviewService build(AppProperties p) {
        return new ReviewService(registrations, documents, history, jobs, cafeSync, delegations, notifications, storage,
                cipher, audit, p, clock, txManager);
    }

    private Registration reg(RegistrationStatus s) {
        Registration r = Fixtures.registration(cipher, s, clock.instant());
        lenient().when(registrations.findById(r.id)).thenReturn(Optional.of(r));
        return r;
    }

    private ErrorCode code(Runnable r) { return assertThrows(ApiException.class, r::run).getCode(); }

    // ---------------------------------------------------------------- who can approve / reject

    @Test
    void employeeWithoutDelegation_cannotApprove_andTheAttemptIsAudited() {
        Registration r = reg(RegistrationStatus.PENDING);
        assertEquals(ErrorCode.FORBIDDEN, code(() -> service.decide(employee, r.id.toString(), "APPROVE", null, "ip")));
        assertEquals(RegistrationStatus.PENDING, r.status);
        verify(audit).record(eq("STAFF"), eq(employee.username()), eq("DECISION_DENIED"), eq("DENIED"), any(), any(), eq("REGISTRATION"), any());
        verifyNoInteractions(cafeSync);
    }

    @Test
    void manager_approves_queuesExactlyOneCafeUpdate_andNotifiesTheStudent() {
        Registration r = reg(RegistrationStatus.PENDING);

        ReviewDtos.Detail d = service.decide(manager, r.id.toString(), "approve", "ok", "ip");

        assertEquals("APPROVED", d.status());
        assertEquals(CafeAccessStatus.UPDATE_PENDING, r.cafeAccessStatus); // NOT allowed until the Cafe system confirms
        assertEquals(manager.username(), r.decidedBy);
        assertNull(r.decidedUnderDelegation);
        verify(cafeSync, times(1)).enqueue(r);
        verify(notifications).notify(r.studentId, NotificationService.APPROVED, r.reference);
        verify(audit).record(eq("STAFF"), eq(manager.username()), eq("REGISTRATION_APPROVED"), eq("SUCCESS"), any(), any(), eq("REGISTRATION"), eq(r.reference));
    }

    @Test
    void employeeWithActiveDelegation_canDecide_andTheDelegationIsRecorded() {
        Registration r = reg(RegistrationStatus.PENDING);
        ApprovalDelegation d = new ApprovalDelegation();
        d.id = UUID.randomUUID();
        when(delegations.activeFor(employee.id())).thenReturn(Optional.of(d));

        service.decide(employee, r.id.toString(), "REJECT", "Documents are not readable", "ip");

        assertEquals(RegistrationStatus.REJECTED, r.status);
        assertEquals(d.id, r.decidedUnderDelegation);
        assertEquals(CafeAccessStatus.ALLOWED, r.cafeAccessStatus);
        verify(audit).record(eq("STAFF"), eq(employee.username()), eq("REGISTRATION_REJECTED"), eq("SUCCESS"),
                org.mockito.ArgumentMatchers.contains("delegation"), any(), eq("REGISTRATION"), eq(r.reference));
        verifyNoInteractions(cafeSync);
    }

    @Test
    void financeAndIct_cannotDecide() {
        Registration r = reg(RegistrationStatus.PENDING);
        assertEquals(ErrorCode.FORBIDDEN, code(() -> service.decide(finance, r.id.toString(), "APPROVE", null, "ip")));
        assertEquals(ErrorCode.FORBIDDEN, code(() -> service.decide(ict, r.id.toString(), "APPROVE", null, "ip")));
    }

    @Test
    void rejectNeedsAReason_andOnlyPendingApplicationsCanBeDecided() {
        Registration pending = reg(RegistrationStatus.PENDING);
        assertEquals(ErrorCode.VALIDATION_ERROR, code(() -> service.decide(manager, pending.id.toString(), "REJECT", " ", "ip")));
        assertEquals(ErrorCode.VALIDATION_ERROR, code(() -> service.decide(manager, pending.id.toString(), "MAYBE", "xxxxx", "ip")));
        Registration done = reg(RegistrationStatus.APPROVED);
        assertEquals(ErrorCode.INVALID_STATE, code(() -> service.decide(manager, done.id.toString(), "REJECT", "too late", "ip")));
    }

    @Test
    void twoStaffDecidingAtOnce_secondGetsCONFLICT() {
        Registration r = reg(RegistrationStatus.PENDING);
        when(registrations.saveAndFlush(r)).thenThrow(new OptimisticLockingFailureException("stale"));
        assertEquals(ErrorCode.CONFLICT, code(() -> service.decide(manager, r.id.toString(), "APPROVE", null, "ip")));
    }

    // ---------------------------------------------------------------- corrections

    @Test
    void employeeCanRequestCorrection_withReason_onPendingOnly() {
        Registration r = reg(RegistrationStatus.PENDING);
        assertEquals(ErrorCode.VALIDATION_ERROR, code(() -> service.requestCorrection(employee, r.id.toString(), "no", "ip")));

        service.requestCorrection(employee, r.id.toString(), "Please upload a clearer ID photo", "ip");

        assertEquals(RegistrationStatus.CORRECTION_REQUIRED, r.status);
        assertEquals("Please upload a clearer ID photo", r.correctionReason);
        verify(notifications).notify(r.studentId, NotificationService.CORRECTION_REQUIRED, r.reference);
        assertEquals(ErrorCode.INVALID_STATE, code(() -> service.requestCorrection(manager, r.id.toString(), "again please", "ip")));
        assertEquals(ErrorCode.FORBIDDEN, code(() -> service.requestCorrection(ict, r.id.toString(), "no access!", "ip")));
    }

    // ---------------------------------------------------------------- viewing

    @Test
    void ictAdmin_hasNoAccessToApplicationsOrDocuments() {
        Registration r = reg(RegistrationStatus.PENDING);
        assertEquals(ErrorCode.FORBIDDEN, code(() -> service.list(ict, null, null, 0, 20)));
        assertEquals(ErrorCode.FORBIDDEN, code(() -> service.detail(ict, r.id.toString(), "ip")));
        assertEquals(ErrorCode.FORBIDDEN, code(() -> service.document(ict, r.id.toString(), UUID.randomUUID().toString(), "ip")));
    }

    @Test
    void cafeStaffSeeMaskedBankNumber_financeSeesItInFull_onlyForApproved() {
        Registration approved = reg(RegistrationStatus.APPROVED);
        assertEquals("*********6789", service.detail(employee, approved.id.toString(), "ip").bankAccount());
        assertEquals("1000123456789", service.detail(finance, approved.id.toString(), "ip").bankAccount());
        verify(audit).record(eq("STAFF"), eq(finance.username()), eq("BANK_ACCOUNT_VIEWED"), eq("SUCCESS"), any(), any(), eq("REGISTRATION"), any());

        Registration pending = reg(RegistrationStatus.PENDING);
        assertEquals(ErrorCode.NOT_FOUND, code(() -> service.detail(finance, pending.id.toString(), "ip"))); // looks like it does not exist
    }

    @Test
    void financeAccessCanBeSwitchedOff() {
        ReviewService off = build(TestProps.withFinance(props, false));
        assertEquals(ErrorCode.FEATURE_DISABLED, code(() -> off.list(finance, null, null, 0, 20)));
        assertEquals(ErrorCode.FEATURE_DISABLED, code(() -> off.setBankVerification(finance, UUID.randomUUID().toString(), "VERIFIED", "ip")));
    }

    @Test
    void documents_areForCafeStaffOnly_andEveryDownloadIsAudited() {
        Registration r = reg(RegistrationStatus.PENDING);
        RegistrationDocument d = new RegistrationDocument();
        d.id = UUID.randomUUID();
        d.registrationId = r.id;
        d.displayName = "id.pdf";
        d.detectedType = "PDF";
        d.storedName = storage.store(d.id, "%PDF-1.4\nx\n%%EOF".getBytes());
        when(documents.findByIdAndRegistrationId(d.id, r.id)).thenReturn(Optional.of(d));

        ReviewDtos.DocumentContent c = service.document(employee, r.id.toString(), d.id.toString(), "ip");

        assertEquals("application/pdf", c.contentType());
        assertTrue(new String(c.bytes()).startsWith("%PDF"));
        verify(audit).record(eq("STAFF"), eq(employee.username()), eq("DOCUMENT_VIEWED"), eq("SUCCESS"), any(), any(), eq("REGISTRATION"), eq(r.reference));
        assertEquals(ErrorCode.FORBIDDEN, code(() -> service.document(finance, r.id.toString(), d.id.toString(), "ip")));
    }

    // ---------------------------------------------------------------- cafe retry + bank verification

    @Test
    void retrySync_isManagerOnly_andOnlyForAFailedUpdate() {
        Registration ok = reg(RegistrationStatus.APPROVED);
        assertEquals(ErrorCode.FORBIDDEN, code(() -> service.retrySync(employee, ok.id.toString(), "ip")));
        assertEquals(ErrorCode.INVALID_STATE, code(() -> service.retrySync(manager, ok.id.toString(), "ip"))); // not failed

        Registration failed = reg(RegistrationStatus.APPROVED);
        failed.cafeAccessStatus = CafeAccessStatus.UPDATE_FAILED;
        when(cafeSync.resetForRetry(failed.id)).thenReturn(true);
        service.retrySync(manager, failed.id.toString(), "ip");
        assertEquals(CafeAccessStatus.UPDATE_PENDING, failed.cafeAccessStatus);
        verify(cafeSync, never()).enqueue(any()); // the SAME job is reset; a retry never creates a second one
    }

    @Test
    void bankVerification_isFinanceOnly_andForApprovedApplications() {
        Registration r = reg(RegistrationStatus.APPROVED);
        assertEquals(ErrorCode.FORBIDDEN, code(() -> service.setBankVerification(manager, r.id.toString(), "VERIFIED", "ip")));
        service.setBankVerification(finance, r.id.toString(), "verified", "ip");
        assertEquals(BankVerification.VERIFIED, r.bankVerification);
        assertEquals(ErrorCode.VALIDATION_ERROR, code(() -> service.setBankVerification(finance, r.id.toString(), "MAGIC", "ip")));
    }
}
