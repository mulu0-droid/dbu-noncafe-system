-- Outbox for the Cafeteria Access System. ONE job per registration, with a fixed idempotency key:
-- retries re-send the SAME key, so the Cafe side (or its adapter) can never create a duplicate grant.
CREATE TABLE cafe_sync_jobs (
    id              UUID PRIMARY KEY,
    registration_id UUID         NOT NULL UNIQUE REFERENCES registrations (id),
    idempotency_key VARCHAR(80)  NOT NULL UNIQUE,
    status          VARCHAR(10)  NOT NULL CHECK (status IN ('PENDING','SUCCESS','FAILED')),
    attempts        INT          NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ  NOT NULL,
    last_error      VARCHAR(300),
    external_ref    VARCHAR(80),
    confirmed_at    TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_sync_due ON cafe_sync_jobs (status, next_attempt_at);

CREATE TABLE finance_reports (
    id           UUID PRIMARY KEY,
    period_id    UUID        NOT NULL REFERENCES registration_periods (id),
    generated_by VARCHAR(64) NOT NULL,
    generated_at TIMESTAMPTZ NOT NULL,
    row_count    INT         NOT NULL,
    status       VARCHAR(12) NOT NULL CHECK (status IN ('GENERATED','SUBMITTED')),
    submitted_by VARCHAR(64),
    submitted_at TIMESTAMPTZ,
    note         VARCHAR(300)
);
-- The set of registrations is frozen at generation time, so the Excel and the printable PDF always list the same rows.
CREATE TABLE finance_report_rows (
    id              BIGSERIAL PRIMARY KEY,
    report_id       UUID NOT NULL REFERENCES finance_reports (id),
    registration_id UUID NOT NULL REFERENCES registrations (id),
    row_no          INT  NOT NULL,
    CONSTRAINT uq_report_registration UNIQUE (report_id, registration_id)
);
