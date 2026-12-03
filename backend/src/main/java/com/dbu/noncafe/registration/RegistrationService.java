package com.dbu.noncafe.registration;

import com.dbu.noncafe.audit.AuditService;
import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.ErrorCode;
import com.dbu.noncafe.crypto.FieldCipher;
import com.dbu.noncafe.eligibility.EligibilityOutcome;
import com.dbu.noncafe.eligibility.EligibilityService;
import com.dbu.noncafe.integration.registrar.RegistrarStudent;
import com.dbu.noncafe.notification.NotificationService;
import com.dbu.noncafe.terms.TermsService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Student-side application lifecycle: submit, view, resubmit after a correction request.
 * Eligibility, terms version and every field are re-checked HERE; nothing the browser says is trusted.
 */
@Service
public class RegistrationService {
    public record Outcome(SubmitResultDto result, boolean replayed) {}

    private record Validated(Network network, String phone, String bank, int termsVersion) {}

    private final EligibilityService eligibility;
    private final TermsService terms;
    private final RegistrationRepository registrations;
    private final RegistrationDocumentRepository documents;
    private final RegistrationHistoryRepository history;
    private final FieldCipher cipher;
    private final DocumentStorage storage;
    private final FileInspector inspector;
    private final NotificationService notifications;
    private final AuditService audit;
    private final Clock clock;
    private final TransactionTemplate tx;

    public RegistrationService(EligibilityService eligibility, TermsService terms, RegistrationRepository registrations,
                               RegistrationDocumentRepository documents, RegistrationHistoryRepository history,
                               FieldCipher cipher, DocumentStorage storage, FileInspector inspector,
                               NotificationService notifications, AuditService audit, Clock clock,
                               PlatformTransactionManager txManager) {
        this.eligibility = eligibility;
        this.terms = terms;
        this.registrations = registrations;
        this.documents = documents;
        this.history = history;
        this.cipher = cipher;
        this.storage = storage;
        this.inspector = inspector;
        this.notifications = notifications;
        this.audit = audit;
        this.clock = clock;
        this.tx = new TransactionTemplate(txManager);
    }

    public Outcome submit(String studentId, SubmitCommand cmd, String ip) {
        String key = requireKey(cmd.idempotencyKey());
        Optional<Registration> replay = registrations.findByStudentIdAndIdempotencyKey(studentId, key);
        if (replay.isPresent()) {
            return new Outcome(result(replay.get()), true); // same key = same answer, nothing is created twice
        }
        Validated v = validate(cmd);
        List<FileInspector.Inspected> files = inspector.inspectAll(cmd.documents());

        EligibilityOutcome e = eligibility.check(studentId);
        switch (e.status()) {
            case ELIGIBLE -> { }
            case PERIOD_CLOSED -> throw new ApiException(ErrorCode.PERIOD_CLOSED);
            case EXISTING_APPLICATION -> throw new ApiException(ErrorCode.DUPLICATE);
            case UNAVAILABLE -> throw new ApiException(ErrorCode.REGISTRAR_UNAVAILABLE);
            case NOT_ELIGIBLE -> throw new ApiException(ErrorCode.STUDENT_INELIGIBLE);
        }

        List<RegistrationDocument> docs = storeFiles(files);
        try {
            Registration saved = tx.execute(status -> persistNew(studentId, e, v, key, docs));
            audit.record("STUDENT", studentId, "REGISTRATION_SUBMITTED", "SUCCESS", saved.reference, ip,
                    "REGISTRATION", saved.reference);
            return new Outcome(result(saved), false);
        } catch (DataIntegrityViolationException ex) {
            cleanup(docs);
            Optional<Registration> again = registrations.findByStudentIdAndIdempotencyKey(studentId, key);
            if (again.isPresent()) {
                return new Outcome(result(again.get()), true); // two identical requests raced: second one replays
            }
            throw new ApiException(ErrorCode.DUPLICATE); // unique index: one active application per period
        } catch (RuntimeException ex) {
            cleanup(docs);
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public Optional<MyRegistrationDto> my(String studentId) {
        return registrations.findFirstByStudentIdOrderBySubmittedAtDesc(studentId).map(this::toMyDto);
    }

    /** Student answers a correction request: fields (and optionally documents) are replaced, status goes back to PENDING. */
    public SubmitResultDto resubmit(String studentId, SubmitCommand cmd, String ip) {
        Registration current = registrations.findFirstByStudentIdOrderBySubmittedAtDesc(studentId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        if (current.status != RegistrationStatus.CORRECTION_REQUIRED) {
            throw new ApiException(ErrorCode.INVALID_STATE, "Only an application with a correction request can be changed.");
        }
        Validated v = validate(cmd);
        boolean replaceDocs = cmd.documents() != null && cmd.documents().stream().anyMatch(f -> f != null && !f.isEmpty());
        List<FileInspector.Inspected> files = replaceDocs ? inspector.inspectAll(cmd.documents()) : List.of();
        List<RegistrationDocument> docs = storeFiles(files);
        try {
            Registration saved = tx.execute(status -> {
                Registration r = registrations.findById(current.id).orElseThrow();
                if (r.status != RegistrationStatus.CORRECTION_REQUIRED) {
                    throw new ApiException(ErrorCode.INVALID_STATE);
                }
                Instant now = clock.instant();
                r.network = v.network();
                r.phoneEnc = cipher.encryptString(v.phone(), r.id.toString());
                r.bankAccountEnc = cipher.encryptString(v.bank(), r.id.toString());
                r.bankLast4 = v.bank().substring(v.bank().length() - 4);
                r.bankVerification = BankVerification.FINANCE_REVIEW;
                r.termsVersion = v.termsVersion();
                r.termsAcceptedAt = now;
                r.status = RegistrationStatus.PENDING;
                r.updatedAt = now;
                registrations.saveAndFlush(r);
                if (!docs.isEmpty()) {
                    documents.findByRegistrationIdAndSupersededFalseOrderByUploadedAt(r.id).forEach(d -> d.superseded = true);
                    for (RegistrationDocument d : docs) {
                        d.registrationId = r.id;
                        d.uploadedAt = now;
                        documents.save(d);
                    }
                }
                history.save(new RegistrationHistory(r.id, "CORRECTION_REQUIRED", "PENDING", "STUDENT", studentId,
                        "Resubmitted after correction request", now));
                notifications.notify(studentId, NotificationService.SUBMITTED, r.reference);
                return r;
            });
            audit.record("STUDENT", studentId, "REGISTRATION_RESUBMITTED", "SUCCESS", saved.reference, ip,
                    "REGISTRATION", saved.reference);
            return result(saved);
        } catch (RuntimeException ex) {
            cleanup(docs);
            throw ex;
        }
    }

    // ---------------------------------------------------------------- helpers

    private Registration persistNew(String studentId, EligibilityOutcome e, Validated v, String key,
                                    List<RegistrationDocument> docs) {
        Instant now = clock.instant();
        UUID id = UUID.randomUUID();
        RegistrarStudent s = e.student();
        Registration r = new Registration();
        r.id = id;
        r.reference = "NC-" + now.atZone(ZoneOffset.UTC).getYear() + "-"
                + String.format("%06d", registrations.nextReferenceNumber());
        r.studentId = studentId;
        r.periodId = e.period().id;
        r.studentName = orDash(s.fullName());
        r.department = orDash(s.department());
        r.faculty = orDash(s.faculty());
        r.academicYear = s.academicYear();
        r.network = v.network();
        r.phoneEnc = cipher.encryptString(v.phone(), id.toString());
        r.bankAccountEnc = cipher.encryptString(v.bank(), id.toString());
        r.bankLast4 = v.bank().substring(v.bank().length() - 4);
        r.bankVerification = BankVerification.FINANCE_REVIEW;
        r.status = RegistrationStatus.PENDING;
        r.cafeAccessStatus = CafeAccessStatus.ALLOWED;
        r.termsVersion = v.termsVersion();
        r.termsAcceptedAt = now;
        r.idempotencyKey = key;
        r.submittedAt = now;
        r.updatedAt = now;
        registrations.saveAndFlush(r); // flush now: the unique indexes are checked here
        for (RegistrationDocument d : docs) {
            d.registrationId = id;
            d.uploadedAt = now;
            documents.save(d);
        }
        history.save(new RegistrationHistory(id, null, "PENDING", "STUDENT", studentId, null, now));
        notifications.notify(studentId, NotificationService.SUBMITTED, r.reference);
        return r;
    }

    private List<RegistrationDocument> storeFiles(List<FileInspector.Inspected> files) {
        List<RegistrationDocument> docs = new ArrayList<>();
        try {
            for (FileInspector.Inspected f : files) {
                RegistrationDocument d = new RegistrationDocument();
                d.id = UUID.randomUUID();
                d.displayName = f.displayName();
                d.detectedType = f.type().name();
                d.sizeBytes = f.bytes().length;
                d.sha256 = f.sha256();
                d.storedName = storage.store(d.id, f.bytes());
                d.superseded = false;
                docs.add(d);
            }
        } catch (RuntimeException ex) {
            cleanup(docs);
            throw ex;
        }
        return docs;
    }

    private void cleanup(List<RegistrationDocument> docs) {
        docs.forEach(d -> storage.deleteQuietly(d.storedName));
    }

    private Validated validate(SubmitCommand cmd) {
        Network network = RegistrationRules.network(cmd.network());
        String phone = RegistrationRules.phone(network, cmd.phone());
        String bank = RegistrationRules.bank(cmd.bankAccountNumber());
        if (cmd.termsVersion() == null || cmd.termsVersion().isBlank()) {
            throw new ApiException(ErrorCode.TERMS_REQUIRED);
        }
        int accepted;
        try {
            accepted = Integer.parseInt(cmd.termsVersion().trim());
        } catch (NumberFormatException ex) {
            throw new ApiException(ErrorCode.TERMS_REQUIRED);
        }
        int current = terms.currentVersionNumber()
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "No terms have been published yet."));
        if (accepted != current) {
            throw new ApiException(ErrorCode.TERMS_OUTDATED);
        }
        return new Validated(network, phone, bank, accepted);
    }

    private static String requireKey(String key) {
        if (key == null || !key.matches("[A-Za-z0-9-]{8,64}")) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "A valid Idempotency-Key header is required.");
        }
        return key;
    }

    private static SubmitResultDto result(Registration r) {
        return new SubmitResultDto(r.reference, r.bankVerification.name());
    }

    private MyRegistrationDto toMyDto(Registration r) {
        String phone = cipher.decryptString(r.phoneEnc, r.id.toString());
        List<MyRegistrationDto.DocumentDto> docs = documents
                .findByRegistrationIdAndSupersededFalseOrderByUploadedAt(r.id).stream()
                .map(d -> new MyRegistrationDto.DocumentDto(d.displayName, d.detectedType, d.sizeBytes)).toList();
        List<MyRegistrationDto.HistoryDto> hist = history.findByRegistrationIdOrderByAtAscIdAsc(r.id).stream()
                .map(h -> new MyRegistrationDto.HistoryDto(h.toStatus, h.at,
                        ("CORRECTION_REQUIRED".equals(h.toStatus) || "REJECTED".equals(h.toStatus)) ? h.reason : null))
                .toList();
        return new MyRegistrationDto(r.reference, r.status.name(), r.submittedAt, r.bankVerification.name(),
                r.cafeAccessStatus.name(), r.network.name(), RegistrationRules.maskPhone(phone),
                RegistrationRules.maskBank(r.bankLast4),
                r.status == RegistrationStatus.CORRECTION_REQUIRED ? r.correctionReason : null,
                r.status == RegistrationStatus.REJECTED ? r.decisionReason : null, docs, hist);
    }

    private static String orDash(String s) {
        return s == null || s.isBlank() ? "-" : s;
    }
}
