package com.dbu.noncafe.staff;

import com.dbu.noncafe.audit.AuditService;
import com.dbu.noncafe.auth.StartResult;
import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.EmailDeliveryException;
import com.dbu.noncafe.common.ErrorCode;
import com.dbu.noncafe.config.AppProperties;
import com.dbu.noncafe.integration.email.OtpEmailSender;
import com.dbu.noncafe.otp.OtpService;
import com.dbu.noncafe.security.RateLimiter;
import com.dbu.noncafe.security.StaffPrincipal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Staff sign-in = password (BCrypt) THEN an emailed one-time code. The code is only issued after the password was right.
 * Accounts lock for 15 minutes after 5 wrong passwords. Unknown users and wrong passwords look identical (401).
 */
@Service
public class StaffAuthService {
    static final int MAX_FAILED = 5;
    static final Duration LOCK = Duration.ofMinutes(15);
    private static final Duration VERIFY_WINDOW = Duration.ofMinutes(10);

    private final StaffUserRepository users;
    private final PasswordEncoder encoder;
    private final OtpService otp;
    private final OtpEmailSender email;
    private final AuditService audit;
    private final AppProperties props;
    private final RateLimiter limiter;
    private final Clock clock;
    private final String dummyHash; // so an unknown username costs the same time as a wrong password

    public StaffAuthService(StaffUserRepository users, PasswordEncoder encoder, OtpService otp, OtpEmailSender email,
                            AuditService audit, AppProperties props, RateLimiter limiter, Clock clock) {
        this.users = users;
        this.encoder = encoder;
        this.otp = otp;
        this.email = email;
        this.audit = audit;
        this.props = props;
        this.limiter = limiter;
        this.clock = clock;
        this.dummyHash = encoder.encode("timing-equaliser-not-a-real-password");
    }

    static String subject(String username) {
        return "S:" + username.trim().toLowerCase(Locale.ROOT);
    }

    public StartResult login(String username, String password, String ip) {
        String u = username.trim().toLowerCase(Locale.ROOT);
        Instant now = clock.instant();
        StaffUser s = users.findByUsernameIgnoreCase(u).orElse(null);
        boolean locked = s != null && s.lockedUntil != null && s.lockedUntil.isAfter(now);
        boolean passwordOk = encoder.matches(password, s != null ? s.passwordHash : dummyHash);
        if (s == null || !s.enabled || locked || !passwordOk) {
            if (s != null && s.enabled && !locked) {
                recordFailure(s.id);
            }
            audit.record("ANONYMOUS", u, "STAFF_LOGIN", locked ? "LOCKED" : "FAILED", null, ip, "STAFF", u);
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS);
        }
        String subject = subject(u);
        if (!otp.mayIssue(subject)) {
            audit.record("STAFF", u, "STAFF_LOGIN", "THROTTLED", null, ip, "STAFF", u);
            throw new ApiException(ErrorCode.RATE_LIMITED, ErrorCode.RATE_LIMITED.defaultMessage(),
                    (int) props.otp().resendCooldown().toSeconds());
        }
        OtpService.Issued issued;
        try {
            issued = otp.issue(subject);
        } catch (DataIntegrityViolationException concurrent) {
            throw new ApiException(ErrorCode.RATE_LIMITED, ErrorCode.RATE_LIMITED.defaultMessage(), 30);
        }
        try {
            email.sendOtp(s.email, issued.code(), props.otp().ttl());
        } catch (EmailDeliveryException e) {
            otp.markSendFailed(issued.challengeId());
            audit.record("STAFF", u, "STAFF_LOGIN", "EMAIL_FAILED", null, ip, "STAFF", u);
            throw e;
        }
        audit.record("STAFF", u, "STAFF_LOGIN", "PASSWORD_OK_CODE_SENT", null, ip, "STAFF", u);
        return new StartResult(props.otp().ttl().toSeconds(), props.otp().resendCooldown().toSeconds());
    }

    @Transactional
    public StaffPrincipal verify(String username, String code, String ip) {
        String u = username.trim().toLowerCase(Locale.ROOT);
        if (!limiter.tryAcquire("verify-staff:" + u, props.otp().verifyAttemptsPerWindow(), VERIFY_WINDOW)) {
            throw new ApiException(ErrorCode.RATE_LIMITED, ErrorCode.RATE_LIMITED.defaultMessage(),
                    (int) VERIFY_WINDOW.toSeconds());
        }
        OtpService.VerifyResult r = otp.verify(subject(u), code);
        if (r != OtpService.VerifyResult.OK) {
            audit.record("ANONYMOUS", u, "STAFF_OTP_VERIFY", r.name(), null, ip, "STAFF", u);
            boolean d = props.otp().detailedErrors();
            throw new ApiException(r == OtpService.VerifyResult.EXPIRED && d ? ErrorCode.OTP_EXPIRED
                    : r == OtpService.VerifyResult.ALREADY_USED && d ? ErrorCode.OTP_USED : ErrorCode.OTP_INVALID);
        }
        StaffUser s = users.findByUsernameIgnoreCase(u).filter(x -> x.enabled)
                .orElseThrow(() -> new ApiException(ErrorCode.OTP_INVALID));
        s.lastLoginAt = clock.instant();
        s.failedAttempts = 0;
        s.lockedUntil = null;
        audit.record("STAFF", u, "STAFF_LOGIN", "SUCCESS", s.role, ip, "STAFF", u);
        return new StaffPrincipal(s.id, s.username, s.displayName, s.role, s.mustChangePassword);
    }

    @Transactional
    public StaffPrincipal changePassword(StaffPrincipal who, String current, String next, String ip) {
        StaffUser s = users.findById(who.id()).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHORIZED));
        if (!encoder.matches(current, s.passwordHash)) {
            audit.record("STAFF", s.username, "PASSWORD_CHANGE", "FAILED", null, ip, "STAFF", s.username);
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS);
        }
        checkPolicy(next, s.username, current);
        s.passwordHash = encoder.encode(next);
        s.mustChangePassword = false;
        audit.record("STAFF", s.username, "PASSWORD_CHANGE", "SUCCESS", null, ip, "STAFF", s.username);
        return who.withPasswordChanged();
    }

    /** Minimal policy: 12-64 characters, a letter and a digit, not the username, not the old password. */
    static void checkPolicy(String pw, String username, String old) {
        boolean ok = pw.length() >= 12 && pw.length() <= 64
                && pw.chars().anyMatch(Character::isLetter) && pw.chars().anyMatch(Character::isDigit)
                && !pw.toLowerCase(Locale.ROOT).contains(username.toLowerCase(Locale.ROOT)) && !pw.equals(old);
        if (!ok) {
            throw new ApiException(ErrorCode.PASSWORD_POLICY,
                    "Use 12-64 characters with letters and digits; do not include your username or reuse your old password.");
        }
    }

    /** Not @Transactional (self-call would bypass the proxy): the explicit save() commits the change. */
    void recordFailure(java.util.UUID id) {
        users.findById(id).ifPresent(s -> {
            s.failedAttempts++;
            if (s.failedAttempts >= MAX_FAILED) {
                s.lockedUntil = clock.instant().plus(LOCK);
                s.failedAttempts = 0;
            }
            users.save(s);
        });
    }
}
