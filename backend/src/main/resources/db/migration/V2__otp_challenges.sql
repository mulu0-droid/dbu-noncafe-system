-- One row per OTP issued. The code itself is never stored, only an HMAC. The student's email is not stored either.
CREATE TABLE otp_challenges (
    id           UUID PRIMARY KEY,
    student_id   VARCHAR(32)  NOT NULL,
    code_hmac    VARCHAR(64)  NOT NULL,
    status       VARCHAR(20)  NOT NULL
                 CHECK (status IN ('ACTIVE','CONSUMED','EXPIRED','LOCKED','SUPERSEDED','SEND_FAILED')),
    attempts     INT          NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    max_attempts INT          NOT NULL CHECK (max_attempts > 0),
    created_at   TIMESTAMPTZ  NOT NULL,
    expires_at   TIMESTAMPTZ  NOT NULL,
    consumed_at  TIMESTAMPTZ,
    CHECK (expires_at > created_at)
);
CREATE INDEX idx_otp_student_created ON otp_challenges (student_id, created_at DESC);
CREATE INDEX idx_otp_created ON otp_challenges (created_at);
-- Database-level guarantee: at most ONE usable code per student, even under concurrent requests.
CREATE UNIQUE INDEX uq_otp_one_active_per_student ON otp_challenges (student_id) WHERE status = 'ACTIVE';
