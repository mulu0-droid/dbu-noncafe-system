package com.dbu.noncafe.otp;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.dbu.noncafe.config.AppProperties;
import com.dbu.noncafe.support.MutableClock;
import com.dbu.noncafe.support.TestProps;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OtpServiceTest {
    private static final String SID = "TEST/0001/15";

    @Mock OtpChallengeRepository repo;

    private final MutableClock clock = new MutableClock(Instant.parse("2026-01-01T10:00:00Z"));
    private final AppProperties props = TestProps.props();
    private final OtpHasher hasher = new OtpHasher(props);
    private OtpService service;

    @BeforeEach
    void setUp() {
        service = new OtpService(repo, hasher, new OtpGenerator(), props, clock);
    }

    private OtpChallenge challenge(String code) {
        UUID id = UUID.randomUUID();
        return new OtpChallenge(id, SID, hasher.hash(SID, id, code), props.otp().maxAttempts(),
                clock.instant(), clock.instant().plus(props.otp().ttl()));
    }

    private void latestIs(OtpChallenge c) {
        when(repo.findFirstByStudentIdOrderByCreatedAtDesc(SID)).thenReturn(Optional.of(c));
    }

    @Test
    void issue_storesOnlyAnHmac_notTheCode_andSupersedesOldCodes() {
        when(repo.saveAndFlush(any(OtpChallenge.class))).thenAnswer(i -> i.getArgument(0));

        OtpService.Issued issued = service.issue(SID);

        verify(repo).changeStatus(SID, OtpStatus.ACTIVE, OtpStatus.SUPERSEDED);
        ArgumentCaptor<OtpChallenge> saved = ArgumentCaptor.forClass(OtpChallenge.class);
        verify(repo).saveAndFlush(saved.capture());
        assertEquals(6, issued.code().length());
        assertNotEquals(issued.code(), saved.getValue().getCodeHmac());
        assertEquals(64, saved.getValue().getCodeHmac().length());
        assertEquals(hasher.hash(SID, issued.challengeId(), issued.code()), saved.getValue().getCodeHmac());
        assertEquals(clock.instant().plus(Duration.ofMinutes(5)), saved.getValue().getExpiresAt());
    }

    @Test
    void verify_correctCode_succeedsOnce_thenIsAlreadyUsed() {
        OtpChallenge c = challenge("123456");
        latestIs(c);

        assertEquals(OtpService.VerifyResult.OK, service.verify(SID, "123456"));
        assertEquals(OtpStatus.CONSUMED, c.getStatus());
        assertEquals(OtpService.VerifyResult.ALREADY_USED, service.verify(SID, "123456"));
    }

    @Test
    void verify_wrongCodes_lockAfterMaxAttempts_evenIfCorrectCodeFollows() {
        OtpChallenge c = challenge("123456"); // max attempts = 3 in TestProps
        latestIs(c);

        assertEquals(OtpService.VerifyResult.INCORRECT, service.verify(SID, "000000"));
        assertEquals(OtpService.VerifyResult.INCORRECT, service.verify(SID, "000001"));
        assertEquals(OtpService.VerifyResult.TOO_MANY_ATTEMPTS, service.verify(SID, "000002"));
        assertEquals(OtpStatus.LOCKED, c.getStatus());
        assertEquals(OtpService.VerifyResult.TOO_MANY_ATTEMPTS, service.verify(SID, "123456"));
    }

    @Test
    void verify_expiredCode_isRejected_evenIfCorrect() {
        OtpChallenge c = challenge("123456");
        latestIs(c);
        clock.advance(Duration.ofMinutes(5)); // exactly at expiry counts as expired

        assertEquals(OtpService.VerifyResult.EXPIRED, service.verify(SID, "123456"));
        assertEquals(OtpStatus.EXPIRED, c.getStatus());
        assertEquals(OtpService.VerifyResult.EXPIRED, service.verify(SID, "123456"));
    }

    @Test
    void verify_unknownStudent_looksLikeAWrongCode() {
        when(repo.findFirstByStudentIdOrderByCreatedAtDesc(SID)).thenReturn(Optional.empty());
        assertEquals(OtpService.VerifyResult.INCORRECT, service.verify(SID, "123456"));
    }

    @Test
    void verify_supersededOrFailedSend_cannotBeUsed() {
        OtpChallenge c = challenge("123456");
        c.setStatus(OtpStatus.SEND_FAILED);
        latestIs(c);
        assertEquals(OtpService.VerifyResult.INCORRECT, service.verify(SID, "123456"));
    }

    @Test
    void mayIssue_blockedDuringCooldown_allowedAfter() {
        when(repo.findFirstByStudentIdAndStatusNotOrderByCreatedAtDesc(SID, OtpStatus.SEND_FAILED))
                .thenReturn(Optional.of(challenge("123456")));
        when(repo.countByStudentIdAndStatusNotAndCreatedAtAfter(eq(SID), eq(OtpStatus.SEND_FAILED), any(Instant.class)))
                .thenReturn(1L);

        assertFalse(service.mayIssue(SID));
        clock.advance(Duration.ofSeconds(61));
        assertTrue(service.mayIssue(SID));
    }

    @Test
    void mayIssue_acceptsAResendAtTheEndOfTheOnScreenCountdown() {
        // The screen counts 60 s from the moment the answer was sent; the code is created slightly later. A grace of 5 s means a
        // Resend pressed exactly at 0:00 is accepted (it used to be dropped silently, so no email arrived).
        when(repo.findFirstByStudentIdAndStatusNotOrderByCreatedAtDesc(SID, OtpStatus.SEND_FAILED))
                .thenReturn(Optional.of(challenge("123456")));
        when(repo.countByStudentIdAndStatusNotAndCreatedAtAfter(eq(SID), eq(OtpStatus.SEND_FAILED), any(Instant.class)))
                .thenReturn(1L);

        clock.advance(Duration.ofSeconds(54));
        assertFalse(service.mayIssue(SID)); // still inside 60 - 5 = 55 s
        clock.advance(Duration.ofSeconds(2));
        assertTrue(service.mayIssue(SID));  // 56 s
    }

    @Test
    void mayIssue_blockedAfterHourlyCap() {
        when(repo.findFirstByStudentIdAndStatusNotOrderByCreatedAtDesc(SID, OtpStatus.SEND_FAILED))
                .thenReturn(Optional.empty());
        when(repo.countByStudentIdAndStatusNotAndCreatedAtAfter(eq(SID), eq(OtpStatus.SEND_FAILED), any(Instant.class)))
                .thenReturn(5L);

        assertFalse(service.mayIssue(SID));
    }
}
