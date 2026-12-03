package com.dbu.noncafe.review;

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
import jakarta.persistence.criteria.Predicate;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Staff side of the application lifecycle. EVERY method checks the caller's role here, in the backend, independent of the
 * route rules and of whatever the frontend hides. Permission matrix: docs/ROLES_AND_PERMISSIONS.md.
 *   CAFE_EMPLOYEE : review, open documents, request corrections        (cannot approve/reject, unless explicitly delegated)
 *   CAFE_MANAGER  : everything above + approve/reject + retry Cafe sync
 *   FINANCE_EMPLOYEE: approved applications only, bank verification    (only if app.finance.access-enabled=true)
 *   ICT_ADMIN     : NO access to applications or documents
 */
@Service
public class ReviewService {
    private final RegistrationRepository registrations;
    private final RegistrationDocumentRepository documents;
    private final RegistrationHistoryRepository history;
    private final CafeSyncJobRepository jobs;
    private final CafeSyncService cafeSync;
    private final DelegationService delegations;
    private final NotificationService notifications;
    private final DocumentStorage storage;
    private final FieldCipher cipher;
    private final AuditService audit;
    private final AppProperties props;
    private final Clock clock;
    private final TransactionTemplate tx;

    public ReviewService(RegistrationRepository registrations, RegistrationDocumentRepository documents,
                         RegistrationHistoryRepository history, CafeSyncJobRepository jobs, CafeSyncService cafeSync,
                         DelegationService delegations, NotificationService notifications, DocumentStorage storage,
                         FieldCipher cipher, AuditService audit, AppProperties props, Clock clock,
                         PlatformTransactionManager txManager) {
        this.registrations = registrations;
        this.documents = documents;
        this.history = history;
        this.jobs = jobs;
        this.cafeSync = cafeSync;
        this.delegations = delegations;
        this.notifications = notifications;
        this.storage = storage;
        this.cipher = cipher;
        this.audit = audit;
        this.props = props;
        this.clock = clock;
        this.tx = new TransactionTemplate(txManager);
    }

    // ------------------------------------------------------------ access rules

    private boolean isCafe(StaffPrincipal a) { return a.hasRole(Roles.CAFE_EMPLOYEE, Roles.CAFE_MANAGER); }

    private boolean isFinance(StaffPrincipal a) { return a.hasRole(Roles.FINANCE_EMPLOYEE); }

    private void requireViewer(StaffPrincipal a) {
        if (isCafe(a)) {
            return;
        }
        if (isFinance(a)) {
            if (!props.finance().accessEnabled()) {
                throw new ApiException(ErrorCode.FEATURE_DISABLED, "Finance access has not been enabled by DBU.");
            }
            return;
        }
        throw new ApiException(ErrorCode.FORBIDDEN); // ICT_ADMIN and anything else
    }

    private void requireCafe(StaffPrincipal a) {
        if (!isCafe(a)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
    }

    // ------------------------------------------------------------ read

    @Transactional(readOnly = true)
    public ReviewDtos.PageDto<ReviewDtos.QueueItem> list(StaffPrincipal actor, String status, String q, int page, int size) {
        requireViewer(actor);
        RegistrationStatus st = null;
        if (status != null && !status.isBlank()) {
            try {
                st = RegistrationStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Unknown status filter.");
            }
        }
        final RegistrationStatus statusFilter = isFinance(actor) ? RegistrationStatus.APPROVED : st; // Finance sees approved only
        final String like = q == null || q.isBlank() ? null : "%" + q.trim().toLowerCase(Locale.ROOT).replace("%", "").replace("_", "") + "%";
        Specification<Registration> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (statusFilter != null) {
                p.add(cb.equal(root.get("status"), statusFilter));
            }
            if (like != null) {
                p.add(cb.or(cb.like(cb.lower(root.get("reference")), like),
                        cb.like(cb.lower(root.get("studentId")), like),
                        cb.like(cb.lower(root.get("studentName")), like)));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
        int safeSize = Math.min(Math.max(size, 1), 50);
        Page<Registration> result = registrations.findAll(spec,
                PageRequest.of(Math.max(page, 0), safeSize, Sort.by(Sort.Direction.DESC, "submittedAt")));
        List<ReviewDtos.QueueItem> items = result.getContent().stream().map(r -> new ReviewDtos.QueueItem(
                r.id.toString(), r.reference, r.studentId, r.studentName, r.department, r.status.name(),
                r.cafeAccessStatus.name(), r.bankVerification.name(), r.submittedAt)).toList();
        return new ReviewDtos.PageDto<>(items, result.getNumber(), result.getSize(), result.getTotalElements());
    }

    public ReviewDtos.Detail detail(StaffPrincipal actor, String id, String ip) {
        requireViewer(actor);
        ReviewDtos.Detail d = inTx(() -> toDetail(actor, load(id, actor)));
        if (isFinance(actor)) {
            audit.record("STAFF", actor.username(), "BANK_ACCOUNT_VIEWED", "SUCCESS", null, ip, "REGISTRATION", d.reference());
        }
        return d;
    }

    public ReviewDtos.DocumentContent document(StaffPrincipal actor, String registrationId, String documentId, String ip) {
        requireCafe(actor); // documents: cafe staff only. Not Finance, not ICT_ADMIN.
        Registration r = load(registrationId, actor);
        RegistrationDocument d = documents.findByIdAndRegistrationId(uuid(documentId), r.id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        byte[] bytes = storage.load(d.storedName, d.id);
        audit.record("STAFF", actor.username(), "DOCUMENT_VIEWED", "SUCCESS", d.id.toString(), ip, "REGISTRATION", r.reference);
        FileInspector.Type type = FileInspector.Type.valueOf(d.detectedType);
        return new ReviewDtos.DocumentContent(bytes, type.mime, d.displayName);
    }

    // ------------------------------------------------------------ actions

    public ReviewDtos.Detail requestCorrection(StaffPrincipal actor, String id, String reason, String ip) {
        requireCafe(actor);
        String why = requireReason(reason);
        String[] ref = new String[1];
        ReviewDtos.Detail result = mutate(() -> {
            Registration r = load(id, actor);
            if (r.status != RegistrationStatus.PENDING) {
                throw new ApiException(ErrorCode.INVALID_STATE, "Only a pending application can be sent back for correction.");
            }
            Instant now = clock.instant();
            r.status = RegistrationStatus.CORRECTION_REQUIRED;
            r.correctionReason = why;
            r.updatedAt = now;
            registrations.saveAndFlush(r);
            history.save(new RegistrationHistory(r.id, "PENDING", "CORRECTION_REQUIRED", "STAFF", actor.username(), why, now));
            notifications.notify(r.studentId, NotificationService.CORRECTION_REQUIRED, r.reference);
            ref[0] = r.reference;
            return toDetail(actor, r);
        });
        audit.record("STAFF", actor.username(), "CORRECTION_REQUESTED", "SUCCESS", why, ip, "REGISTRATION", ref[0]);
        return result;
    }

    public ReviewDtos.Detail decide(StaffPrincipal actor, String id, String decision, String reason, String ip) {
        requireCafe(actor);
        boolean approve = "APPROVE".equalsIgnoreCase(decision);
        boolean reject = "REJECT".equalsIgnoreCase(decision);
        if (!approve && !reject) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "decision must be APPROVE or REJECT.");
        }
        String why = reason == null ? null : reason.trim();
        if (reject && (why == null || why.length() < 5)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "A reason is required to reject an application.");
        }
        // Authorisation FIRST (before the application is even loaded), so an unauthorised caller learns nothing about it.
        final UUID delegationId;
        try {
            delegationId = authorizeDecision(actor); // manager, or an employee with an ACTIVE explicit delegation
        } catch (ApiException e) {
            audit.record("STAFF", actor.username(), "DECISION_DENIED", "DENIED", decision, ip, "REGISTRATION", id);
            throw e;
        }
        String[] ref = new String[1];
        ReviewDtos.Detail result = mutate(() -> {
            Registration r = load(id, actor);
            if (r.status != RegistrationStatus.PENDING) {
                throw new ApiException(ErrorCode.INVALID_STATE, "Only a pending application can be decided.");
            }
            Instant now = clock.instant();
            RegistrationStatus from = r.status;
            r.status = approve ? RegistrationStatus.APPROVED : RegistrationStatus.REJECTED;
            r.decisionReason = why;
            r.decidedBy = actor.username();
            r.decidedAt = now;
            r.decidedUnderDelegation = delegationId;
            r.updatedAt = now;
            if (approve) {
                r.cafeAccessStatus = CafeAccessStatus.UPDATE_PENDING; // becomes DENIED only after the cafeteria block is confirmed
            } else {
                r.cafeAccessStatus = CafeAccessStatus.ALLOWED;
            }
            registrations.saveAndFlush(r); // optimistic lock: a concurrent decision fails here
            if (approve) {
                cafeSync.enqueue(r);
            }
            history.save(new RegistrationHistory(r.id, from.name(), r.status.name(), "STAFF", actor.username(), why, now));
            notifications.notify(r.studentId, approve ? NotificationService.APPROVED : NotificationService.REJECTED, r.reference);
            ref[0] = r.reference;
            return toDetail(actor, r);
        });
        String detail = (approve ? "approved" : "rejected") + (delegationId != null ? " under delegation " + delegationId : "")
                + (why != null ? ": " + why : "");
        audit.record("STAFF", actor.username(), approve ? "REGISTRATION_APPROVED" : "REGISTRATION_REJECTED", "SUCCESS",
                detail, ip, "REGISTRATION", ref[0]);
        return result;
    }

    public ReviewDtos.Detail retrySync(StaffPrincipal actor, String id, String ip) {
        if (!actor.hasRole(Roles.CAFE_MANAGER)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        String[] ref = new String[1];
        ReviewDtos.Detail result = mutate(() -> {
            Registration r = load(id, actor);
            if (r.status != RegistrationStatus.APPROVED || r.cafeAccessStatus != CafeAccessStatus.UPDATE_FAILED) {
                throw new ApiException(ErrorCode.INVALID_STATE, "Only a failed Cafe update can be retried.");
            }
            if (!cafeSync.resetForRetry(r.id)) {
                throw new ApiException(ErrorCode.INVALID_STATE, "There is no failed Cafe update to retry.");
            }
            r.cafeAccessStatus = CafeAccessStatus.UPDATE_PENDING;
            r.updatedAt = clock.instant();
            registrations.saveAndFlush(r);
            ref[0] = r.reference;
            return toDetail(actor, r);
        });
        audit.record("STAFF", actor.username(), "CAFE_SYNC_RETRY", "SUCCESS", null, ip, "REGISTRATION", ref[0]);
        return result;
    }

    public ReviewDtos.Detail setBankVerification(StaffPrincipal actor, String id, String outcome, String ip) {
        if (!isFinance(actor)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        requireViewer(actor); // also checks that Finance access is enabled
        BankVerification bv;
        try {
            bv = BankVerification.valueOf(outcome.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Unknown bank verification outcome.");
        }
        String[] ref = new String[1];
        ReviewDtos.Detail result = mutate(() -> {
            Registration r = load(id, actor);
            if (r.status != RegistrationStatus.APPROVED) {
                throw new ApiException(ErrorCode.INVALID_STATE, "Bank verification applies to approved applications.");
            }
            r.bankVerification = bv;
            r.updatedAt = clock.instant();
            registrations.saveAndFlush(r);
            ref[0] = r.reference;
            return toDetail(actor, r);
        });
        audit.record("STAFF", actor.username(), "BANK_VERIFICATION_SET", "SUCCESS", bv.name(), ip, "REGISTRATION", ref[0]);
        return result;
    }

    // ------------------------------------------------------------ helpers

    /** @return the delegation id when an employee decides under delegation, null for a manager. */
    private UUID authorizeDecision(StaffPrincipal actor) {
        if (actor.hasRole(Roles.CAFE_MANAGER)) {
            return null;
        }
        Optional<ApprovalDelegation> d = delegations.activeFor(actor.id());
        if (d.isEmpty()) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Only a Cafe Manager (or an employee with an active delegation) can decide.");
        }
        return d.get().id;
    }

    private ReviewDtos.Detail toDetail(StaffPrincipal actor, Registration r) {
        boolean finance = isFinance(actor);
        String phone = cipher.decryptString(r.phoneEnc, r.id.toString());
        String bank = finance ? cipher.decryptString(r.bankAccountEnc, r.id.toString()) : RegistrationRules.maskBank(r.bankLast4);
        List<ReviewDtos.DocumentRow> docs = finance ? List.of() : documents
                .findByRegistrationIdAndSupersededFalseOrderByUploadedAt(r.id).stream()
                .map(d -> new ReviewDtos.DocumentRow(d.id.toString(), d.displayName, d.detectedType, d.sizeBytes)).toList();
        List<ReviewDtos.HistoryRow> hist = history.findByRegistrationIdOrderByAtAscIdAsc(r.id).stream()
                .map(h -> new ReviewDtos.HistoryRow(h.fromStatus, h.toStatus, h.actorType, h.actorId, h.reason, h.at)).toList();
        ReviewDtos.SyncInfo sync = jobs.findByRegistrationId(r.id)
                .map(j -> new ReviewDtos.SyncInfo(j.status, j.attempts, j.lastError, j.nextAttemptAt)).orElse(null);
        boolean pending = r.status == RegistrationStatus.PENDING;
        boolean manager = actor.hasRole(Roles.CAFE_MANAGER);
        boolean delegated = actor.hasRole(Roles.CAFE_EMPLOYEE) && delegations.activeFor(actor.id()).isPresent();
        ReviewDtos.Capabilities caps = new ReviewDtos.Capabilities(
                isCafe(actor) && pending,
                (manager || delegated) && pending,
                manager && r.status == RegistrationStatus.APPROVED && r.cafeAccessStatus == CafeAccessStatus.UPDATE_FAILED,
                finance && r.status == RegistrationStatus.APPROVED,
                isCafe(actor));
        return new ReviewDtos.Detail(r.id.toString(), r.reference, r.studentId, r.studentName, r.department, r.faculty,
                r.academicYear, r.status.name(), r.cafeAccessStatus.name(), r.bankVerification.name(), r.network.name(),
                phone, bank, r.termsVersion, r.termsAcceptedAt, r.submittedAt, r.correctionReason, r.decisionReason,
                r.decidedBy, r.decidedAt, r.decidedUnderDelegation != null, docs, hist, sync, caps);
    }

    /** Loads an application; Finance can only ever load approved ones (others look like "not found"). */
    private Registration load(String id, StaffPrincipal actor) {
        Registration r = registrations.findById(uuid(id)).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        if (isFinance(actor) && r.status != RegistrationStatus.APPROVED) {
            throw new ApiException(ErrorCode.NOT_FOUND);
        }
        return r;
    }

    private <T> T inTx(Supplier<T> s) {
        return tx.execute(status -> s.get());
    }

    private <T> T mutate(Supplier<T> s) {
        try {
            return tx.execute(status -> s.get());
        } catch (OptimisticLockingFailureException e) {
            throw new ApiException(ErrorCode.CONFLICT);
        }
    }

    private static String requireReason(String reason) {
        String r = reason == null ? "" : reason.trim();
        if (r.length() < 5) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "A reason of at least 5 characters is required.");
        }
        return r;
    }

    private static UUID uuid(String s) {
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            throw new ApiException(ErrorCode.NOT_FOUND);
        }
    }
}
