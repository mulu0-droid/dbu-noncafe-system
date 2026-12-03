package com.dbu.noncafe.otp;

import com.dbu.noncafe.config.AppProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OtpService {

    public enum VerifyResult { OK, INCORRECT, EXPIRED, ALREADY_USED, TOO_MANY_ATTEMPTS }

    /** The plaintext code exists only here, in memory, long enough to email it. */
    public record Issued(UUID challengeId, String code) {}

    private static final UUID NO_CHALLENGE = new UUID(0L, 0L);

    private final OtpChallengeRepository repository;
    private final OtpHasher hasher;
    private final OtpGenerator generator;
    private final AppProperties.Otp cfg;
    private final Clock clock;

    public OtpService(OtpChallengeRepository repository, OtpHasher hasher, OtpGenerator generator,
                      AppProperties props, Clock clock) {
        this.repository = repository;
        this.hasher = hasher;
        this.generator = generator;
        this.cfg = props.otp();
        this.clock = clock;
    }

    /** Resend cooldown + hourly cap. Cheap DB check, done BEFORE calling the Registrar or the mail server. */
    @Transactional(readOnly = true)
    public boolean mayIssue(String studentId) {
        Instant now = clock.instant();
        Optional<OtpChallenge> last =
                repository.findFirstByStudentIdAndStatusNotOrderByCreatedAtDesc(studentId, OtpStatus.SEND_FAILED);
        // The on-screen countdown starts when the answer is sent, but the code is created a moment LATER (background work).
        // Without a small grace, a Resend pressed exactly at 0:00 would be refused silently and no email would arrive.
        Duration effective = cfg.resendCooldown().minus(cfg.resendGrace());
        if (effective.isNegative()) {
            effective = Duration.ZERO;
        }
        if (last.isPresent() && last.get().getCreatedAt().plus(effective).isAfter(now)) {
            return false;
        }
        long lastHour = repository.countByStudentIdAndStatusNotAndCreatedAtAfter(
                studentId, OtpStatus.SEND_FAILED, now.minus(Duration.ofHours(1)));
        return lastHour < cfg.maxPerHour();
    }

    @Transactional
    public Issued issue(String studentId) {
        Instant now = clock.instant();
        repository.changeStatus(studentId, OtpStatus.ACTIVE, OtpStatus.SUPERSEDED); // old codes stop working
        String code = generator.generate(cfg.length());
        UUID id = UUID.randomUUID();
        OtpChallenge challenge = new OtpChallenge(id, studentId, hasher.hash(studentId, id, code),
                cfg.maxAttempts(), now, now.plus(cfg.ttl()));
        repository.saveAndFlush(challenge); // flush now so the one-active-code constraint is checked here
        return new Issued(id, code);
    }

    /** The email could not be sent: kill the code so it cannot be used and does not count against the student. */
    @Transactional
    public void markSendFailed(UUID challengeId) {
        repository.findById(challengeId).ifPresent(c -> {
            if (c.getStatus() == OtpStatus.ACTIVE) {
                c.setStatus(OtpStatus.SEND_FAILED);
            }
        });
    }

    /**
     * Returns a result instead of throwing, on purpose: a thrown exception would roll the transaction back
     * and undo the failed-attempt counter, letting an attacker guess forever.
     */
    @Transactional
    public VerifyResult verify(String studentId, String code) {
        Instant now = clock.instant();
        Optional<OtpChallenge> found = repository.findFirstByStudentIdOrderByCreatedAtDesc(studentId); // row-locked
        if (found.isEmpty()) {
            hasher.hash(studentId, NO_CHALLENGE, code); // same CPU work as a real check, so timing does not reveal the ID
            return VerifyResult.INCORRECT; // same answer as a wrong code: does not reveal whether the ID exists
        }
        OtpChallenge c = found.get();
        switch (c.getStatus()) {
            case CONSUMED: return VerifyResult.ALREADY_USED;
            case LOCKED: return VerifyResult.TOO_MANY_ATTEMPTS;
            case EXPIRED: return VerifyResult.EXPIRED;
            case SUPERSEDED:
            case SEND_FAILED: return VerifyResult.INCORRECT;
            case ACTIVE: break;
        }
        if (!now.isBefore(c.getExpiresAt())) {
            c.setStatus(OtpStatus.EXPIRED);
            return VerifyResult.EXPIRED;
        }
        byte[] expected = c.getCodeHmac().getBytes(StandardCharsets.UTF_8);
        byte[] actual = hasher.hash(studentId, c.getId(), code).getBytes(StandardCharsets.UTF_8);
        if (MessageDigest.isEqual(expected, actual)) { // constant-time comparison
            c.setStatus(OtpStatus.CONSUMED);
            c.setConsumedAt(now);
            return VerifyResult.OK;
        }
        c.setAttempts(c.getAttempts() + 1);
        if (c.getAttempts() >= c.getMaxAttempts()) {
            c.setStatus(OtpStatus.LOCKED);
            return VerifyResult.TOO_MANY_ATTEMPTS;
        }
        return VerifyResult.INCORRECT;
    }

    /** Housekeeping: remove old challenges (audit_logs keeps the history that matters). */
    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void purgeOld() {
        repository.deleteCreatedBefore(clock.instant().minus(Duration.ofDays(7)));
    }
}
