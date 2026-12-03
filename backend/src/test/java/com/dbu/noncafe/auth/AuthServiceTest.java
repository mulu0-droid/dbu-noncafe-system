package com.dbu.noncafe.auth;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.dbu.noncafe.audit.AuditService;
import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.EmailDeliveryException;
import com.dbu.noncafe.common.ErrorCode;
import com.dbu.noncafe.common.RegistrarUnavailableException;
import com.dbu.noncafe.config.AppProperties;
import com.dbu.noncafe.integration.email.OtpEmailSender;
import com.dbu.noncafe.integration.registrar.RegistrarClient;
import com.dbu.noncafe.integration.registrar.RegistrarStudent;
import com.dbu.noncafe.otp.OtpService;
import com.dbu.noncafe.security.AuthenticatedUser;
import com.dbu.noncafe.security.InMemoryRateLimiter;
import com.dbu.noncafe.security.RateLimiter;
import com.dbu.noncafe.support.MutableClock;
import com.dbu.noncafe.support.TestProps;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    private static final String SID = "DEMO0001";

    @Mock RegistrarClient registrar;
    @Mock OtpService otp;
    @Mock OtpEmailSender email;
    @Mock AuditService audit;

    private final MutableClock clock = new MutableClock(Instant.parse("2026-01-01T10:00:00Z"));
    private final RegistrarStudent student = new RegistrarStudent(SID, "Selam Tadesse", "Computer Science",
            "Faculty of Computing", 3, "demo0001@students.demo.invalid", "ACTIVE", "REGISTERED");
    private AuthService service;

    private AuthService build(AppProperties props, Executor executor) {
        return new AuthService(registrar, otp, email, audit, props, new InMemoryRateLimiter(clock), executor);
    }

    @BeforeEach
    void setUp() {
        service = build(TestProps.props(), Runnable::run); // run the "background" work inline so tests can see it
    }

    @Test
    void answerIsIdenticalForKnownUnknownAndThrottledIds() {
        // known
        when(otp.mayIssue(SID)).thenReturn(true);
        when(registrar.findByStudentId(SID)).thenReturn(Optional.of(student));
        when(otp.issue(SID)).thenReturn(new OtpService.Issued(UUID.randomUUID(), "123456"));
        StartResult known = service.requestOtp(SID, "1.1.1.1", false);
        // unknown
        when(otp.mayIssue("NOPE")).thenReturn(true);
        when(registrar.findByStudentId("NOPE")).thenReturn(Optional.empty());
        StartResult unknown = service.requestOtp("nope", "1.1.1.1", false);
        // throttled
        when(otp.mayIssue("SLOW")).thenReturn(false);
        StartResult throttled = service.requestOtp("SLOW", "1.1.1.1", true);

        assertEquals(new StartResult(300, 60), known);
        assertEquals(known, unknown);
        assertEquals(known, throttled);
    }

    @Test
    void unknownStudent_nothingIsIssuedOrSent() {
        when(otp.mayIssue("NOPE")).thenReturn(true);
        when(registrar.findByStudentId("NOPE")).thenReturn(Optional.empty());

        service.requestOtp("nope", "1.2.3.4", false); // also checks upper-casing

        verify(otp, never()).issue(any());
        verifyNoInteractions(email);
    }

    @Test
    void qualifyingStudent_codeGoesToTheRegistrarEmailOnly() {
        when(otp.mayIssue(SID)).thenReturn(true);
        when(registrar.findByStudentId(SID)).thenReturn(Optional.of(student));
        when(otp.issue(SID)).thenReturn(new OtpService.Issued(UUID.randomUUID(), "123456"));

        service.requestOtp(SID, "1.2.3.4", false);

        verify(email).sendOtp(eq("demo0001@students.demo.invalid"), eq("123456"), eq(Duration.ofMinutes(5)));
    }

    @Test
    void studentWithoutEmail_getsNoCode() {
        RegistrarStudent noEmail = new RegistrarStudent("DEMO0006", "Kidus Worku", "History",
                "Faculty of Social Sciences and Humanities", 2, null, "ACTIVE", "REGISTERED");
        when(otp.mayIssue("DEMO0006")).thenReturn(true);
        when(registrar.findByStudentId("DEMO0006")).thenReturn(Optional.of(noEmail));

        StartResult r = service.requestOtp("DEMO0006", "1.2.3.4", false);

        assertEquals(new StartResult(300, 60), r); // the student cannot tell the difference from the response
        verify(otp, never()).issue(any());
        verifyNoInteractions(email);
    }

    @Test
    void emailOutsideAllowedDomains_isNeverUsed() {
        AppProperties restricted = TestProps.withEmail(TestProps.props(),
                new AppProperties.Email("no-reply@example.edu", java.util.List.of("dbu.edu.et")));
        AuthService svc = build(restricted, Runnable::run);
        when(otp.mayIssue(SID)).thenReturn(true);
        when(registrar.findByStudentId(SID)).thenReturn(Optional.of(student));

        svc.requestOtp(SID, "1.2.3.4", false);

        verify(otp, never()).issue(any());
        verifyNoInteractions(email);
    }

    @Test
    void overlappingRequestsForTheSameId_issueOnlyOneCode() {
        UUID id = UUID.randomUUID();
        when(otp.mayIssue(SID)).thenReturn(true);
        when(otp.issue(SID)).thenReturn(new OtpService.Issued(id, "123456"));
        // While the first request is still talking to the Registrar, a second one (double click / retry) arrives.
        when(registrar.findByStudentId(SID)).thenAnswer(inv -> {
            service.requestOtp(SID, "1.2.3.4", false);
            return Optional.of(student);
        });

        service.requestOtp(SID, "1.2.3.4", false);

        verify(otp, times(1)).issue(SID);           // one code only: a second one would invalidate the first
        verify(email, times(1)).sendOtp(any(), any(), any());
        verify(audit).record(any(), eq(SID), any(), eq("DEDUPED"), any(), any());
    }

    @Test
    void whyNoEmailWasSent_isAuditedForOperators_notShownToTheStudent() {
        RegistrarStudent noEmail = new RegistrarStudent("DEMO0006", "Kidus", "History", "Social", 2, null, "ACTIVE", "REGISTERED");
        when(otp.mayIssue("DEMO0006")).thenReturn(true);
        when(registrar.findByStudentId("DEMO0006")).thenReturn(Optional.of(noEmail));
        service.requestOtp("DEMO0006", "ip", false);
        verify(audit).record(any(), eq("DEMO0006"), any(), eq("NO_MATCH"), org.mockito.ArgumentMatchers.contains("no email"), any());
    }

    @Test
    void throttledStudent_doesNotCallRegistrarOrEmail() {
        when(otp.mayIssue(SID)).thenReturn(false);

        service.requestOtp(SID, "1.2.3.4", true);

        verifyNoInteractions(registrar, email);
    }

    @Test
    void registrarDown_doesNotChangeTheAnswer_andNothingIsSent() {
        when(otp.mayIssue(SID)).thenReturn(true);
        when(registrar.findByStudentId(SID)).thenThrow(new RegistrarUnavailableException("down"));

        StartResult r = assertDoesNotThrow(() -> service.requestOtp(SID, "1.2.3.4", false));

        assertEquals(new StartResult(300, 60), r);
        verify(otp, never()).issue(any());
        verifyNoInteractions(email);
        verify(audit).record(any(), eq(SID), any(), eq("REGISTRAR_UNAVAILABLE"), any(), any());
    }

    @Test
    void emailFailure_invalidatesTheCode_withoutChangingTheAnswer() {
        UUID id = UUID.randomUUID();
        when(otp.mayIssue(SID)).thenReturn(true);
        when(registrar.findByStudentId(SID)).thenReturn(Optional.of(student));
        when(otp.issue(SID)).thenReturn(new OtpService.Issued(id, "123456"));
        doThrow(new EmailDeliveryException("smtp down", null)).when(email).sendOtp(any(), any(), any());

        assertDoesNotThrow(() -> service.requestOtp(SID, "1.2.3.4", false));

        verify(otp).markSendFailed(id);
        verify(audit).record(any(), eq(SID), any(), eq("EMAIL_FAILED"), any(), any());
    }

    @Test
    void busyServer_refusesEveryoneAlike_with429() {
        AuthService busy = build(TestProps.props(), r -> { throw new RejectedExecutionException("full"); });

        ApiException ex = assertThrows(ApiException.class, () -> busy.requestOtp(SID, "1.2.3.4", false));

        assertEquals(ErrorCode.RATE_LIMITED, ex.getCode());
        assertNotNull(ex.getRetryAfterSeconds());
    }

    @Test
    void verify_ok_returnsStudentPrincipal() {
        when(otp.verify(SID, "123456")).thenReturn(OtpService.VerifyResult.OK);

        AuthenticatedUser user = service.verify(SID, "123456", "1.2.3.4");

        assertEquals(SID, user.studentId());
        assertTrue(user.roles().contains(AuthenticatedUser.ROLE_STUDENT));
    }

    @Test
    void verify_defaultMode_expiredUsedAndLockedAllLookInvalid() {
        for (OtpService.VerifyResult r : new OtpService.VerifyResult[]{
                OtpService.VerifyResult.INCORRECT, OtpService.VerifyResult.EXPIRED,
                OtpService.VerifyResult.ALREADY_USED, OtpService.VerifyResult.TOO_MANY_ATTEMPTS}) {
            AuthService svc = build(TestProps.props(false), Runnable::run); // fresh limiter each time
            when(otp.verify(SID, "000000")).thenReturn(r);
            ApiException ex = assertThrows(ApiException.class, () -> svc.verify(SID, "000000", "1.2.3.4"));
            assertEquals(ErrorCode.OTP_INVALID, ex.getCode(), "result " + r);
        }
    }

    @Test
    void verify_detailedMode_mapsToSpecificCodes() {
        AuthService svc = build(TestProps.props(true), Runnable::run);
        when(otp.verify(SID, "000000")).thenReturn(OtpService.VerifyResult.EXPIRED)
                .thenReturn(OtpService.VerifyResult.ALREADY_USED)
                .thenReturn(OtpService.VerifyResult.TOO_MANY_ATTEMPTS);

        assertEquals(ErrorCode.OTP_EXPIRED, assertThrows(ApiException.class, () -> svc.verify(SID, "000000", "ip")).getCode());
        assertEquals(ErrorCode.OTP_USED, assertThrows(ApiException.class, () -> svc.verify(SID, "000000", "ip")).getCode());
        assertEquals(ErrorCode.RATE_LIMITED, assertThrows(ApiException.class, () -> svc.verify(SID, "000000", "ip")).getCode());
    }

    @Test
    void verify_perIdLimit_appliesToKnownAndUnknownIdsAlike() {
        when(otp.verify(any(), any())).thenReturn(OtpService.VerifyResult.INCORRECT);
        for (String id : new String[]{SID, "NOSUCHID"}) { // limit is 3 attempts per window in TestProps
            for (int i = 0; i < 3; i++) {
                assertEquals(ErrorCode.OTP_INVALID,
                        assertThrows(ApiException.class, () -> service.verify(id, "000000", "ip")).getCode());
            }
            ApiException limited = assertThrows(ApiException.class, () -> service.verify(id, "000000", "ip"));
            assertEquals(ErrorCode.RATE_LIMITED, limited.getCode());
            assertEquals(600, limited.getRetryAfterSeconds());
        }
        verify(otp, times(6)).verify(any(), any()); // the 4th attempt per ID never reached the OTP service
    }
}
