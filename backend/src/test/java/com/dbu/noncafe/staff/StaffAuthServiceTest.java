package com.dbu.noncafe.staff;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.dbu.noncafe.audit.AuditService;
import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.ErrorCode;
import com.dbu.noncafe.integration.email.OtpEmailSender;
import com.dbu.noncafe.otp.OtpService;
import com.dbu.noncafe.security.InMemoryRateLimiter;
import com.dbu.noncafe.security.StaffPrincipal;
import com.dbu.noncafe.support.MutableClock;
import com.dbu.noncafe.support.TestProps;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@ExtendWith(MockitoExtension.class)
class StaffAuthServiceTest {
    @Mock StaffUserRepository users;
    @Mock OtpService otp;
    @Mock OtpEmailSender email;
    @Mock AuditService audit;

    private final MutableClock clock = new MutableClock(Instant.parse("2026-03-01T10:00:00Z"));
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4); // cheap in tests; 12 in production
    private StaffAuthService service;
    private StaffUser user;

    @BeforeEach
    void setUp() {
        service = new StaffAuthService(users, encoder, otp, email, audit, TestProps.props(), new InMemoryRateLimiter(clock), clock);
        user = new StaffUser();
        user.id = UUID.randomUUID();
        user.username = "demo.manager";
        user.email = "demo.manager@staff.demo.invalid";
        user.displayName = "Demo Manager";
        user.role = "CAFE_MANAGER";
        user.passwordHash = encoder.encode("Correct-horse-42");
        user.enabled = true;
        user.mustChangePassword = false;
    }

    private ErrorCode loginCode(String name, String pw) {
        return assertThrows(ApiException.class, () -> service.login(name, pw, "ip")).getCode();
    }

    @Test
    void correctPassword_sendsTheCodeToTheStaffEmail_notBefore() {
        when(users.findByUsernameIgnoreCase("demo.manager")).thenReturn(Optional.of(user));
        when(otp.mayIssue("S:demo.manager")).thenReturn(true);
        when(otp.issue("S:demo.manager")).thenReturn(new OtpService.Issued(UUID.randomUUID(), "123456"));

        service.login("Demo.Manager", "Correct-horse-42", "ip");

        verify(email).sendOtp(eq("demo.manager@staff.demo.invalid"), eq("123456"), any(Duration.class));
    }

    @Test
    void wrongPasswordAndUnknownUserLookIdentical_andNoCodeIsSent() {
        when(users.findByUsernameIgnoreCase("demo.manager")).thenReturn(Optional.of(user));
        when(users.findByUsernameIgnoreCase("nobody")).thenReturn(Optional.empty());
        when(users.findById(user.id)).thenReturn(Optional.of(user));

        assertEquals(ErrorCode.INVALID_CREDENTIALS, loginCode("demo.manager", "wrong-password-1"));
        assertEquals(ErrorCode.INVALID_CREDENTIALS, loginCode("nobody", "wrong-password-1"));
        verifyNoInteractions(email);
        verify(otp, never()).issue(any());
    }

    @Test
    void fiveWrongPasswords_lockTheAccount_evenTheRightPasswordIsRefusedWhileLocked() {
        when(users.findByUsernameIgnoreCase("demo.manager")).thenReturn(Optional.of(user));
        when(users.findById(user.id)).thenReturn(Optional.of(user));
        for (int i = 0; i < 5; i++) {
            assertEquals(ErrorCode.INVALID_CREDENTIALS, loginCode("demo.manager", "wrong-password-1"));
        }
        assertNotNull(user.lockedUntil);
        assertEquals(ErrorCode.INVALID_CREDENTIALS, loginCode("demo.manager", "Correct-horse-42")); // locked
        verifyNoInteractions(email);

        clock.advance(Duration.ofMinutes(16));
        when(otp.mayIssue(any())).thenReturn(true);
        when(otp.issue(any())).thenReturn(new OtpService.Issued(UUID.randomUUID(), "654321"));
        assertDoesNotThrow(() -> service.login("demo.manager", "Correct-horse-42", "ip")); // lock expired
    }

    @Test
    void disabledAccount_cannotSignIn() {
        user.enabled = false;
        when(users.findByUsernameIgnoreCase("demo.manager")).thenReturn(Optional.of(user));
        assertEquals(ErrorCode.INVALID_CREDENTIALS, loginCode("demo.manager", "Correct-horse-42"));
        verifyNoInteractions(email);
    }

    @Test
    void emailFailure_invalidatesTheCode() {
        UUID challenge = UUID.randomUUID();
        when(users.findByUsernameIgnoreCase("demo.manager")).thenReturn(Optional.of(user));
        when(otp.mayIssue(any())).thenReturn(true);
        when(otp.issue(any())).thenReturn(new OtpService.Issued(challenge, "123456"));
        doThrow(new com.dbu.noncafe.common.EmailDeliveryException("smtp", null)).when(email).sendOtp(any(), any(), any());

        assertThrows(com.dbu.noncafe.common.EmailDeliveryException.class, () -> service.login("demo.manager", "Correct-horse-42", "ip"));
        verify(otp).markSendFailed(challenge);
    }

    @Test
    void verify_buildsThePrincipal_andRefusesBadCodes() {
        when(users.findByUsernameIgnoreCase("demo.manager")).thenReturn(Optional.of(user));
        when(otp.verify("S:demo.manager", "123456")).thenReturn(OtpService.VerifyResult.OK);
        StaffPrincipal p = service.verify("demo.manager", "123456", "ip");
        assertEquals("CAFE_MANAGER", p.role());
        assertEquals(user.id, p.id());
        assertNotNull(user.lastLoginAt);

        when(otp.verify("S:demo.manager", "000000")).thenReturn(OtpService.VerifyResult.INCORRECT);
        assertEquals(ErrorCode.OTP_INVALID, assertThrows(ApiException.class, () -> service.verify("demo.manager", "000000", "ip")).getCode());
    }

    @Test
    void passwordChange_enforcesPolicy_andClearsTheTemporaryFlag() {
        user.mustChangePassword = true;
        when(users.findById(user.id)).thenReturn(Optional.of(user));
        StaffPrincipal who = new StaffPrincipal(user.id, user.username, user.displayName, user.role, true);

        for (String bad : new String[]{"short1", "onlylettersonlyletters", "demo.manager-12345", "Correct-horse-42"}) {
            assertEquals(ErrorCode.PASSWORD_POLICY, assertThrows(ApiException.class,
                    () -> service.changePassword(who, "Correct-horse-42", bad, "ip")).getCode(), bad);
        }
        assertEquals(ErrorCode.INVALID_CREDENTIALS, assertThrows(ApiException.class,
                () -> service.changePassword(who, "not-my-password-9", "Brand-new-pass-77", "ip")).getCode());

        StaffPrincipal updated = service.changePassword(who, "Correct-horse-42", "Brand-new-pass-77", "ip");
        assertFalse(updated.mustChangePassword());
        assertFalse(user.mustChangePassword);
        assertTrue(encoder.matches("Brand-new-pass-77", user.passwordHash));
    }
}
