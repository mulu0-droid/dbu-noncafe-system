package com.dbu.noncafe.auth;

import com.dbu.noncafe.audit.AuditService;
import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.EmailDeliveryException;
import com.dbu.noncafe.common.ErrorCode;
import com.dbu.noncafe.common.RegistrarUnavailableException;
import com.dbu.noncafe.common.StudentIds;
import com.dbu.noncafe.config.AppProperties;
import com.dbu.noncafe.integration.email.OtpEmailSender;
import com.dbu.noncafe.integration.registrar.RegistrarClient;
import com.dbu.noncafe.integration.registrar.RegistrarStudent;
import com.dbu.noncafe.otp.OtpService;
import com.dbu.noncafe.security.AuthenticatedUser;
import com.dbu.noncafe.security.RateLimiter;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * Student identification + OTP login. This is NOT eligibility and NOT approval:
 * a signed-in student is only proven to control their official university mailbox.
 *
 * Privacy rule: nothing observable from outside may reveal whether a student ID exists, whether it was throttled,
 * or whether/where an email was sent. So /auth/start answers immediately with a constant result and does all
 * ID-dependent work afterwards in a background executor.
 */
@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final Duration VERIFY_WINDOW = Duration.ofMinutes(10);

    private final RegistrarClient registrar;
    private final OtpService otpService;
    private final OtpEmailSender emailSender;
    private final AuditService audit;
    private final AppProperties props;
    private final RateLimiter limiter;
    private final Executor executor;
    private final Set<String> inFlight = ConcurrentHashMap.newKeySet();

    public AuthService(RegistrarClient registrar, OtpService otpService, OtpEmailSender emailSender,
                       AuditService audit, AppProperties props, RateLimiter limiter,
                       @Qualifier("otpExecutor") Executor executor) {
        this.registrar = registrar;
        this.otpService = otpService;
        this.emailSender = emailSender;
        this.audit = audit;
        this.props = props;
        this.limiter = limiter;
        this.executor = executor;
    }

    /** Returns at once, with the same content for every ID. The work happens in the background. */
    public StartResult requestOtp(String rawUniversityId, String ip, boolean resend) {
        String id = StudentIds.normalize(rawUniversityId);
        String action = resend ? "OTP_RESEND" : "OTP_START";
        try {
            executor.execute(() -> processOtpRequest(id, ip, action));
        } catch (RejectedExecutionException busy) {
            // Queue full: refuse for EVERYONE alike. Never depends on the ID.
            throw new ApiException(ErrorCode.RATE_LIMITED, ErrorCode.RATE_LIMITED.defaultMessage(), 30);
        }
        return new StartResult(props.otp().ttl().toSeconds(), props.otp().resendCooldown().toSeconds());
    }

    /** Runs in the background. Never throws: failures are audited and logged, never shown per student. */
    void processOtpRequest(String id, String ip, String action) {
        // One request per ID at a time. Two overlapping requests (double click, retry) would otherwise issue TWO codes and the
        // second would invalidate the first, so a student could type the code from the older email and be refused.
        if (!inFlight.add(id)) {
            outcome(id, action, "DEDUPED", "a request for this ID is already being processed", ip);
            return;
        }
        try {
            // 1. Cooldown + hourly cap (database). Saves Registrar calls and prevents email bombing.
            if (!otpService.mayIssue(id)) {
                outcome(id, action, "THROTTLED", "cooldown or hourly limit", ip);
                return;
            }
            // 2. Ask the Registrar. Only a record that qualifies gets a code.
            Optional<RegistrarStudent> student = registrar.findByStudentId(id);
            if (student.isEmpty()) {
                outcome(id, action, "NO_MATCH", "no registrar record", ip);
                return;
            }
            String problem = emailProblem(student.get());
            if (problem != null) {
                outcome(id, action, "NO_MATCH", problem, ip);
                return;
            }
            // 3. Issue the code. The destination is ALWAYS the Registrar's email, never anything the user typed.
            OtpService.Issued issued;
            try {
                issued = otpService.issue(id);
            } catch (DataIntegrityViolationException concurrentRequest) {
                outcome(id, action, "THROTTLED", "concurrent request", ip);
                return;
            }
            // 4. Send outside any DB transaction. If sending fails, the code is invalidated.
            try {
                emailSender.sendOtp(student.get().officialEmail(), issued.code(), props.otp().ttl());
            } catch (EmailDeliveryException e) {
                otpService.markSendFailed(issued.challengeId());
                Throwable root = e.getCause() == null ? e : e.getCause();
                outcome(id, action, "EMAIL_FAILED", "smtp: " + root.getClass().getSimpleName(), ip);
                return;
            }
            outcome(id, action, "SENT", null, ip);
        } catch (RegistrarUnavailableException e) {
            outcome(id, action, "REGISTRAR_UNAVAILABLE", null, ip);
            log.error("Registrar unavailable while processing an OTP request: {}", e.getMessage());
        } catch (RuntimeException e) {
            outcome(id, action, "ERROR", e.getClass().getSimpleName(), ip);
            log.error("Unexpected error while processing an OTP request", e);
        } finally {
            inFlight.remove(id);
        }
    }

    /** Audit row + one log line (never the code, never the email address; the ID appears only as a short tag). */
    private void outcome(String id, String action, String outcome, String detail, String ip) {
        audit.record("ANONYMOUS", id, action, outcome, detail, ip);
        log.info("OTP {} id#{} outcome={}{}", action, Integer.toHexString(id.hashCode()), outcome, detail == null ? "" : " (" + detail + ")");
    }

    public AuthenticatedUser verify(String rawUniversityId, String code, String ip) {
        String id = StudentIds.normalize(rawUniversityId);
        // Per-ID attempt limit that applies to EVERY ID (known or not), so being throttled reveals nothing.
        if (!limiter.tryAcquire("verify-id:" + id, props.otp().verifyAttemptsPerWindow(), VERIFY_WINDOW)) {
            audit.record("ANONYMOUS", id, "OTP_VERIFY", "RATE_LIMITED", null, ip);
            throw new ApiException(ErrorCode.RATE_LIMITED, ErrorCode.RATE_LIMITED.defaultMessage(),
                    (int) VERIFY_WINDOW.toSeconds());
        }
        OtpService.VerifyResult result = otpService.verify(id, code);
        audit.record(result == OtpService.VerifyResult.OK ? "STUDENT" : "ANONYMOUS", id, "OTP_VERIFY",
                result.name(), null, ip);
        boolean detailed = props.otp().detailedErrors();
        return switch (result) {
            case OK -> new AuthenticatedUser(id, List.of(AuthenticatedUser.ROLE_STUDENT));
            case INCORRECT -> throw new ApiException(ErrorCode.OTP_INVALID);
            // By default expired / used / locked all look like "invalid": otherwise "expired" would tell an attacker
            // that this ID really requested a code. detailedErrors=true is for demos/UX only.
            case EXPIRED -> throw new ApiException(detailed ? ErrorCode.OTP_EXPIRED : ErrorCode.OTP_INVALID);
            case ALREADY_USED -> throw new ApiException(detailed ? ErrorCode.OTP_USED : ErrorCode.OTP_INVALID);
            case TOO_MANY_ATTEMPTS -> throw detailed
                    ? new ApiException(ErrorCode.RATE_LIMITED, ErrorCode.RATE_LIMITED.defaultMessage(),
                            (int) props.otp().resendCooldown().toSeconds())
                    : new ApiException(ErrorCode.OTP_INVALID);
        };
    }

    /** @return null when the record has a usable official email, otherwise a short reason (audit only, never shown to the student) */
    private String emailProblem(RegistrarStudent s) {
        String email = s.officialEmail();
        if (email == null || email.isBlank()) {
            return "no email on record";
        }
        if (email.indexOf('@') < 1) {
            return "email on record is malformed";
        }
        List<String> allowed = props.email().allowedDomains();
        if (allowed == null || allowed.isEmpty()) {
            return null;
        }
        String domain = email.substring(email.indexOf('@') + 1).toLowerCase(Locale.ROOT);
        if (allowed.stream().noneMatch(d -> d.trim().equalsIgnoreCase(domain))) {
            log.error("Registrar returned an email outside EMAIL_ALLOWED_DOMAINS for student id#{}", Integer.toHexString(s.studentId().hashCode()));
            return "email domain not in EMAIL_ALLOWED_DOMAINS";
        }
        return null;
    }
}
