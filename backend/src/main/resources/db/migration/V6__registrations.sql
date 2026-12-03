CREATE SEQUENCE registration_ref_seq START 1;

-- Official data (name, department) is copied ONLY as a snapshot at submission, for staff review and reports.
-- The Registrar stays the authority. Phone and bank account are encrypted (AES-GCM) by the application.
CREATE TABLE registrations (
    id                       UUID PRIMARY KEY,
    reference                VARCHAR(20)  NOT NULL UNIQUE,
    student_id               VARCHAR(30)  NOT NULL,
    period_id                UUID         NOT NULL REFERENCES registration_periods (id),
    student_name             VARCHAR(150) NOT NULL,
    department               VARCHAR(100) NOT NULL,
    faculty                  VARCHAR(120) NOT NULL,
    academic_year            INT,
    network                  VARCHAR(20)  NOT NULL CHECK (network IN ('ETHIO_TELECOM','SAFARICOM')),
    phone_enc                VARCHAR(400) NOT NULL,
    bank_account_enc         VARCHAR(400) NOT NULL,
    bank_last4               VARCHAR(4)   NOT NULL,
    bank_verification        VARCHAR(20)  NOT NULL DEFAULT 'FINANCE_REVIEW'
                             CHECK (bank_verification IN ('VERIFIED','FINANCE_REVIEW','NAME_MISMATCH')),
    status                   VARCHAR(25)  NOT NULL
                             CHECK (status IN ('PENDING','CORRECTION_REQUIRED','APPROVED','REJECTED')),
    cafe_access_status       VARCHAR(20)  NOT NULL DEFAULT 'DENIED'
                             CHECK (cafe_access_status IN ('ALLOWED','DENIED','UPDATE_PENDING','UPDATE_FAILED')),
    terms_version            INT          NOT NULL,
    terms_accepted_at        TIMESTAMPTZ  NOT NULL,
    idempotency_key          VARCHAR(64)  NOT NULL,
    submitted_at             TIMESTAMPTZ  NOT NULL,
    updated_at               TIMESTAMPTZ  NOT NULL,
    correction_reason        VARCHAR(500),
    decision_reason          VARCHAR(500),
    decided_by               VARCHAR(64),
    decided_at               TIMESTAMPTZ,
    decided_under_delegation UUID,
    version                  BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_student_idempotency UNIQUE (student_id, idempotency_key)
);
-- Database-level duplicate prevention: one active application per student per period, even under concurrent requests.
CREATE UNIQUE INDEX uq_one_active_registration ON registrations (student_id, period_id)
    WHERE status IN ('PENDING','CORRECTION_REQUIRED','APPROVED');
CREATE INDEX idx_reg_status ON registrations (status, submitted_at DESC);
CREATE INDEX idx_reg_student ON registrations (student_id, submitted_at DESC);
CREATE INDEX idx_reg_period_status ON registrations (period_id, status);

CREATE TABLE registration_documents (
    id              UUID PRIMARY KEY,
    registration_id UUID         NOT NULL REFERENCES registrations (id),
    display_name    VARCHAR(120) NOT NULL,
    detected_type   VARCHAR(10)  NOT NULL CHECK (detected_type IN ('PDF','JPEG','PNG')),
    size_bytes      BIGINT       NOT NULL,
    sha256          VARCHAR(64)  NOT NULL,
    stored_name     VARCHAR(60)  NOT NULL UNIQUE,
    uploaded_at     TIMESTAMPTZ  NOT NULL,
    superseded      BOOLEAN      NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_doc_registration ON registration_documents (registration_id);

CREATE TABLE registration_history (
    id              BIGSERIAL PRIMARY KEY,
    registration_id UUID        NOT NULL REFERENCES registrations (id),
    from_status     VARCHAR(25),
    to_status       VARCHAR(25) NOT NULL,
    actor_type      VARCHAR(20) NOT NULL,
    actor_id        VARCHAR(64) NOT NULL,
    reason          VARCHAR(500),
    at              TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_hist_registration ON registration_history (registration_id, at);
CREATE TRIGGER trg_registration_history_immutable
    BEFORE UPDATE OR DELETE ON registration_history
    FOR EACH ROW EXECUTE FUNCTION audit_logs_immutable();

CREATE TABLE notifications (
    id                     UUID PRIMARY KEY,
    student_id             VARCHAR(30) NOT NULL,
    type                   VARCHAR(40) NOT NULL,
    registration_reference VARCHAR(20),
    created_at             TIMESTAMPTZ NOT NULL,
    read_at                TIMESTAMPTZ
);
CREATE INDEX idx_notif_student ON notifications (student_id, created_at DESC);
