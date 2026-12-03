package com.dbu.noncafe.audit;

import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Records who did what and when. Never put OTP codes, emails or tokens in "detail". */
@Service
public class AuditService {
    private static final Logger log = LoggerFactory.getLogger(AuditService.class);
    private final AuditLogRepository repository;
    private final Clock clock;

    public AuditService(AuditLogRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    // REQUIRES_NEW: the audit row is saved even if the surrounding business transaction rolls back.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String actorType, String actorId, String action, String outcome, String detail, String ip) {
        record(actorType, actorId, action, outcome, detail, ip, null, null);
    }

    /** Same, with the object the action was about (REGISTRATION, REPORT, STAFF, CONFIG, ...). */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String actorType, String actorId, String action, String outcome, String detail, String ip,
                       String targetType, String targetId) {
        try {
            repository.save(new AuditLog(clock.instant(), actorType, trunc(actorId, 64), action, outcome,
                    trunc(detail, 500), trunc(ip, 45), trunc(targetType, 30), trunc(targetId, 64)));
        } catch (RuntimeException e) {
            log.error("Failed to write audit log for action {}", action, e);
        }
    }

    private static String trunc(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
