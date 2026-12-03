-- Business configuration. Nothing here is a confirmed DBU rule: all of it is editable by the policy owner (CAFE_MANAGER).
CREATE TABLE registration_periods (
    id             UUID PRIMARY KEY,
    name           VARCHAR(100) NOT NULL,
    semester_label VARCHAR(50)  NOT NULL,
    opens_at       TIMESTAMPTZ  NOT NULL,
    closes_at      TIMESTAMPTZ  NOT NULL,
    created_by     VARCHAR(64)  NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL,
    CHECK (closes_at > opens_at)
);
CREATE INDEX idx_period_window ON registration_periods (opens_at, closes_at);

-- One row. EMPTY allowed_academic_statuses means NOBODY is eligible until the policy owner configures it (safe default).
CREATE TABLE eligibility_rules (
    id                            INT PRIMARY KEY CHECK (id = 1),
    allowed_academic_statuses     VARCHAR(500) NOT NULL DEFAULT '',
    allowed_registration_statuses VARCHAR(500) NOT NULL DEFAULT '',
    min_academic_year             INT,
    max_academic_year             INT,
    version                       INT NOT NULL DEFAULT 1,
    updated_by                    VARCHAR(64),
    updated_at                    TIMESTAMPTZ
);
INSERT INTO eligibility_rules (id) VALUES (1);

CREATE TABLE terms_versions (
    id           UUID PRIMARY KEY,
    version      INT          NOT NULL UNIQUE,
    title        VARCHAR(200) NOT NULL,
    content_json TEXT         NOT NULL,
    published_by VARCHAR(64)  NOT NULL,
    published_at TIMESTAMPTZ  NOT NULL
);
