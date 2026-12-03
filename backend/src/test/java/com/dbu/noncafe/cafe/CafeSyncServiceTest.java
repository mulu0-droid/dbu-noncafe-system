package com.dbu.noncafe.cafe;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

import com.dbu.noncafe.audit.AuditService;
import com.dbu.noncafe.crypto.FieldCipher;
import com.dbu.noncafe.notification.NotificationService;
import com.dbu.noncafe.registration.CafeAccessStatus;
import com.dbu.noncafe.registration.Registration;
import com.dbu.noncafe.registration.RegistrationRepository;
import com.dbu.noncafe.registration.RegistrationStatus;
import com.dbu.noncafe.support.Fixtures;
import com.dbu.noncafe.support.MutableClock;
import com.dbu.noncafe.support.TestProps;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.PlatformTransactionManager;

@ExtendWith(MockitoExtension.class)
class CafeSyncServiceTest {
    @Mock CafeSyncJobRepository jobs;
    @Mock RegistrationRepository registrations;
    @Mock NotificationService notifications;
    @Mock AuditService audit;
    @Mock PlatformTransactionManager txManager;
    @Mock ObjectProvider<CafeAccessClient> provider;

    private final MutableClock clock = new MutableClock(Instant.parse("2026-03-01T10:00:00Z"));
    private final MockCafeAccessClient cafe = new MockCafeAccessClient();
    private Registration reg;
    private CafeSyncJob job;
    private CafeSyncService service;

    @BeforeEach
    void setUp() {
        reg = Fixtures.registration(new FieldCipher(TestProps.props()), RegistrationStatus.APPROVED, clock.instant());
        job = new CafeSyncJob();
        job.id = UUID.randomUUID();
        job.registrationId = reg.id;
        job.idempotencyKey = "NC-BLOCK-" + reg.reference;
        job.status = CafeSyncJob.PENDING;
        job.nextAttemptAt = clock.instant();
        service = new CafeSyncService(jobs, registrations, notifications, audit, TestProps.props(), clock, provider, txManager);
    }

    private void wire() {
        when(provider.getIfAvailable()).thenReturn(cafe);
        when(jobs.lockDue(any(), anyInt())).thenReturn(List.of(job));
        when(jobs.findById(job.id)).thenReturn(Optional.of(job));
        when(registrations.findById(reg.id)).thenReturn(Optional.of(reg));
    }

    @Test
    void confirmedGrant_marksAllowedOnlyAfterConfirmation() {
        wire();
        assertEquals(1, service.processDue());
        assertEquals(CafeSyncJob.SUCCESS, job.status);
        assertEquals(CafeAccessStatus.DENIED, reg.cafeAccessStatus);
        assertNotNull(job.externalRef);
        verify(notifications).notify(reg.studentId, NotificationService.NON_CAFE_ACTIVE, reg.reference);
    }

    @Test
    void outage_neverMarksAllowed_retriesLater_thenSucceedsWithoutDuplicates() {
        wire();
        cafe.setFailing(true);
        service.processDue();
        assertEquals(CafeSyncJob.PENDING, job.status);
        assertEquals(1, job.attempts);
        assertNotEquals(CafeAccessStatus.DENIED, reg.cafeAccessStatus);
        assertTrue(job.nextAttemptAt.isAfter(clock.instant())); // backoff

        cafe.setFailing(false);
        clock.advance(Duration.ofMinutes(5));
        service.processDue();
        assertEquals(CafeSyncJob.SUCCESS, job.status);
        assertEquals(CafeAccessStatus.DENIED, reg.cafeAccessStatus);
        assertEquals(1, cafe.distinctBlocks());
    }

    @Test
    void retryingTheSameKeyNeverCreatesASecondGrant() {
        cafe.blockAccess("DEMO0001", job.idempotencyKey);
        cafe.blockAccess("DEMO0001", job.idempotencyKey); // e.g. we crashed after the Cafe system confirmed, then retried
        assertEquals(2, cafe.totalCalls());
        assertEquals(1, cafe.distinctBlocks());
    }

    @Test
    void afterTooManyFailures_jobFailsVisibly_andAManagerRetryReusesTheSameJob() {
        wire();
        cafe.setFailing(true);
        for (int i = 0; i < 3; i++) { // maxAttempts = 3 in TestProps
            service.processDue();
            clock.advance(Duration.ofHours(1));
        }
        assertEquals(CafeSyncJob.FAILED, job.status);
        assertEquals(CafeAccessStatus.UPDATE_FAILED, reg.cafeAccessStatus);

        when(jobs.findByRegistrationId(reg.id)).thenReturn(Optional.of(job));
        assertTrue(service.resetForRetry(reg.id));
        assertEquals(CafeSyncJob.PENDING, job.status);
        assertEquals(0, job.attempts);
        cafe.setFailing(false);
        reg.cafeAccessStatus = CafeAccessStatus.UPDATE_PENDING;
        service.processDue();
        assertEquals(CafeAccessStatus.DENIED, reg.cafeAccessStatus);
        assertEquals(1, cafe.distinctBlocks());
    }

    @Test
    void resetForRetry_onlyAppliesToFailedJobs() {
        when(jobs.findByRegistrationId(reg.id)).thenReturn(Optional.of(job)); // PENDING
        assertFalse(service.resetForRetry(reg.id));
    }

    @Test
    void disabledMode_leavesJobsQueued() {
        when(provider.getIfAvailable()).thenReturn(null);
        assertEquals(0, service.processDue());
        verifyNoInteractions(jobs);
    }

    @Test
    void backoffGrowsAndIsCapped() {
        assertEquals(Duration.ofSeconds(30), CafeSyncService.backoff(1));
        assertEquals(Duration.ofSeconds(60), CafeSyncService.backoff(2));
        assertEquals(Duration.ofSeconds(900), CafeSyncService.backoff(20));
    }
}
