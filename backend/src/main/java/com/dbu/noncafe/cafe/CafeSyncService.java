package com.dbu.noncafe.cafe;

import com.dbu.noncafe.audit.AuditService;
import com.dbu.noncafe.config.AppProperties;
import com.dbu.noncafe.notification.NotificationService;
import com.dbu.noncafe.registration.CafeAccessStatus;
import com.dbu.noncafe.registration.Registration;
import com.dbu.noncafe.registration.RegistrationRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Outbox pattern. Approving an application writes the decision AND one job in the same transaction (nothing is lost).
 * A worker then calls the Cafe adapter with the job's FIXED idempotency key; a retry re-sends the same key, so it can
 * never create a duplicate block request. "DENIED" is written only after the adapter returns confirmed=true.
 */
@Service
public class CafeSyncService {
    private static final Logger log = LoggerFactory.getLogger(CafeSyncService.class);
    private static final Duration LEASE = Duration.ofMinutes(2);

    private record Claim(UUID jobId, UUID registrationId, String studentId, String key) {}

    private final CafeSyncJobRepository jobs;
    private final RegistrationRepository registrations;
    private final NotificationService notifications;
    private final AuditService audit;
    private final AppProperties props;
    private final Clock clock;
    private final ObjectProvider<CafeAccessClient> client;
    private final TransactionTemplate tx;

    public CafeSyncService(CafeSyncJobRepository jobs, RegistrationRepository registrations,
                           NotificationService notifications, AuditService audit, AppProperties props, Clock clock,
                           ObjectProvider<CafeAccessClient> client, PlatformTransactionManager txManager) {
        this.jobs = jobs;
        this.registrations = registrations;
        this.notifications = notifications;
        this.audit = audit;
        this.props = props;
        this.clock = clock;
        this.client = client;
        this.tx = new TransactionTemplate(txManager);
    }

    /** Joins the approval transaction. The unique constraint on registration_id makes a second job impossible. */
    @Transactional
    public CafeSyncJob enqueue(Registration r) {
        Instant now = clock.instant();
        CafeSyncJob j = new CafeSyncJob();
        j.id = UUID.randomUUID();
        j.registrationId = r.id;
        j.idempotencyKey = "NC-BLOCK-" + r.reference;
        j.status = CafeSyncJob.PENDING;
        j.attempts = 0;
        j.nextAttemptAt = now;
        j.createdAt = now;
        j.updatedAt = now;
        return jobs.save(j);
    }

    /** Manager action. Re-uses the SAME job and key: a retry can never duplicate. */
    @Transactional
    public boolean resetForRetry(UUID registrationId) {
        CafeSyncJob j = jobs.findByRegistrationId(registrationId).orElse(null);
        if (j == null || !CafeSyncJob.FAILED.equals(j.status)) {
            return false;
        }
        Instant now = clock.instant();
        j.status = CafeSyncJob.PENDING;
        j.attempts = 0;
        j.nextAttemptAt = now;
        j.lastError = null;
        j.updatedAt = now;
        return true;
    }

    /** Called by the worker. Returns how many jobs were attempted. */
    public int processDue() {
        CafeAccessClient c = client.getIfAvailable();
        if (c == null) {
            return 0; // mode DISABLED: jobs stay queued
        }
        List<Claim> claims = tx.execute(s -> claimDue());
        if (claims == null) {
            return 0;
        }
        for (Claim claim : claims) {
            try {
                CafeAccessClient.CafeResult res = c.blockAccess(claim.studentId(), claim.key());
                tx.executeWithoutResult(s -> complete(claim, res));
            } catch (RuntimeException ex) {
                String msg = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
                log.warn("Cafe sync attempt failed for job {}: {}", claim.jobId(), msg);
                try {
                    tx.executeWithoutResult(s -> failed(claim, msg));
                } catch (RuntimeException inner) {
                    log.error("Could not record a failed Cafe sync attempt (will be retried after the lease)", inner);
                }
            }
        }
        return claims.size();
    }

    private List<Claim> claimDue() {
        Instant now = clock.instant();
        List<Claim> out = new ArrayList<>();
        for (CafeSyncJob j : jobs.lockDue(now, 10)) {
            Registration r = registrations.findById(j.registrationId).orElse(null);
            if (r == null) {
                continue;
            }
            j.nextAttemptAt = now.plus(LEASE); // lease: nobody else picks it up while we work (and if we crash, it comes back)
            j.updatedAt = now;
            out.add(new Claim(j.id, r.id, r.studentId, j.idempotencyKey));
        }
        return out;
    }

    private void complete(Claim c, CafeAccessClient.CafeResult res) {
        CafeSyncJob j = jobs.findById(c.jobId()).orElseThrow();
        if (CafeSyncJob.SUCCESS.equals(j.status)) {
            return; // already confirmed earlier
        }
        if (!res.confirmed()) {
            failed(c, "Cafe system did not confirm the update");
            return;
        }
        Instant now = clock.instant();
        j.status = CafeSyncJob.SUCCESS;
        j.externalRef = res.externalRef();
        j.confirmedAt = now;
        j.lastError = null;
        j.updatedAt = now;
        Registration r = registrations.findById(c.registrationId()).orElseThrow();
        r.cafeAccessStatus = CafeAccessStatus.DENIED;
        r.updatedAt = now;
        registrations.save(r);
        notifications.notify(r.studentId, NotificationService.NON_CAFE_ACTIVE, r.reference);
        audit.record("SYSTEM", "cafe-sync", "CAFE_ACCESS_BLOCKED", "SUCCESS", "attempts " + (j.attempts + 1), null,
                "REGISTRATION", r.reference);
    }

    private void failed(Claim c, String message) {
        CafeSyncJob j = jobs.findById(c.jobId()).orElseThrow();
        if (CafeSyncJob.SUCCESS.equals(j.status)) {
            return;
        }
        Instant now = clock.instant();
        j.attempts++;
        j.lastError = message.length() > 300 ? message.substring(0, 300) : message;
        j.updatedAt = now;
        if (j.attempts >= props.cafe().maxAttempts()) {
            j.status = CafeSyncJob.FAILED;
            Registration r = registrations.findById(c.registrationId()).orElseThrow();
            r.cafeAccessStatus = CafeAccessStatus.UPDATE_FAILED;
            r.updatedAt = now;
            registrations.save(r);
            audit.record("SYSTEM", "cafe-sync", "CAFE_SYNC_FAILED", "FAILED", j.lastError, null, "REGISTRATION", r.reference);
        } else {
            j.nextAttemptAt = now.plus(backoff(j.attempts));
        }
    }

    /** 30 s, 60 s, 2 min, 4 min ... capped at 15 min. */
    static Duration backoff(int attempts) {
        long seconds = 30L * (1L << Math.min(attempts - 1, 10));
        return Duration.ofSeconds(Math.min(seconds, 900));
    }
}
