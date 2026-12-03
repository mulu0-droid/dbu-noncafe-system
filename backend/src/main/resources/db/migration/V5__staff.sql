CREATE TABLE staff_users (
    id                   UUID PRIMARY KEY,
    username             VARCHAR(28)  NOT NULL,
    email                VARCHAR(150) NOT NULL,
    display_name         VARCHAR(100) NOT NULL,
    password_hash        VARCHAR(100) NOT NULL,
    role                 VARCHAR(20)  NOT NULL CHECK (role IN ('CAFE_EMPLOYEE','CAFE_MANAGER','FINANCE_EMPLOYEE','ICT_ADMIN')),
    enabled              BOOLEAN      NOT NULL DEFAULT TRUE,
    must_change_password BOOLEAN      NOT NULL DEFAULT TRUE,
    failed_attempts      INT          NOT NULL DEFAULT 0,
    locked_until         TIMESTAMPTZ,
    created_at           TIMESTAMPTZ  NOT NULL,
    created_by           VARCHAR(64)  NOT NULL,
    last_login_at        TIMESTAMPTZ
);
CREATE UNIQUE INDEX uq_staff_username_lower ON staff_users (lower(username));

-- Explicit, time-limited, revocable permission for an employee to approve/reject. Every use is audited.
CREATE TABLE approval_delegations (
    id          UUID PRIMARY KEY,
    delegate_id UUID         NOT NULL REFERENCES staff_users (id),
    granted_by  UUID         NOT NULL REFERENCES staff_users (id),
    reason      VARCHAR(300) NOT NULL,
    valid_from  TIMESTAMPTZ  NOT NULL,
    valid_until TIMESTAMPTZ  NOT NULL,
    revoked_at  TIMESTAMPTZ,
    revoked_by  UUID,
    created_at  TIMESTAMPTZ  NOT NULL,
    CHECK (valid_until > valid_from)
);
CREATE INDEX idx_deleg_delegate ON approval_delegations (delegate_id);
