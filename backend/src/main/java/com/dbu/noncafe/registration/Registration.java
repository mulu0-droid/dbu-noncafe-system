package com.dbu.noncafe.registration;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** One non-cafe application. Phone and bank account are stored encrypted; name/department are a submission-time snapshot. */
@Entity
@Table(name = "registrations")
public class Registration {
    @Id public UUID id;
    @Column(nullable = false, unique = true) public String reference;
    @Column(name = "student_id", nullable = false) public String studentId;
    @Column(name = "period_id", nullable = false) public UUID periodId;
    @Column(name = "student_name", nullable = false) public String studentName;
    @Column(nullable = false) public String department;
    @Column(nullable = false) public String faculty;
    @Column(name = "academic_year") public Integer academicYear;
    @Enumerated(EnumType.STRING) @Column(nullable = false) public Network network;
    @Column(name = "phone_enc", nullable = false) public String phoneEnc;
    @Column(name = "bank_account_enc", nullable = false) public String bankAccountEnc;
    @Column(name = "bank_last4", nullable = false) public String bankLast4;
    @Enumerated(EnumType.STRING) @Column(name = "bank_verification", nullable = false) public BankVerification bankVerification;
    @Enumerated(EnumType.STRING) @Column(nullable = false) public RegistrationStatus status;
    @Enumerated(EnumType.STRING) @Column(name = "cafe_access_status", nullable = false) public CafeAccessStatus cafeAccessStatus;
    @Column(name = "terms_version", nullable = false) public int termsVersion;
    @Column(name = "terms_accepted_at", nullable = false) public Instant termsAcceptedAt;
    @Column(name = "idempotency_key", nullable = false) public String idempotencyKey;
    @Column(name = "submitted_at", nullable = false) public Instant submittedAt;
    @Column(name = "updated_at", nullable = false) public Instant updatedAt;
    @Column(name = "correction_reason") public String correctionReason;
    @Column(name = "decision_reason") public String decisionReason;
    @Column(name = "decided_by") public String decidedBy;
    @Column(name = "decided_at") public Instant decidedAt;
    @Column(name = "decided_under_delegation") public UUID decidedUnderDelegation;
    @Version public Long version; // optimistic lock: two staff cannot both decide the same application

    public Registration() {}
}
