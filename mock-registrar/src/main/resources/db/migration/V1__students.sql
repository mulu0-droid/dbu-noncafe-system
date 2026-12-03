-- DEMO REGISTRAR DATABASE. Every row is fictional. Never load real student data here.
CREATE TABLE students (
    student_id          VARCHAR(30)  PRIMARY KEY,
    full_name           VARCHAR(150) NOT NULL,
    university_email    VARCHAR(150),
    department          VARCHAR(100) NOT NULL,
    faculty             VARCHAR(120) NOT NULL,
    academic_year       SMALLINT     NOT NULL CHECK (academic_year BETWEEN 1 AND 7),
    academic_status     VARCHAR(20)  NOT NULL,
    registration_status VARCHAR(20)  NOT NULL,
    demo_record         BOOLEAN      NOT NULL DEFAULT TRUE CHECK (demo_record = TRUE),
    -- Value lists below are DEMO values. The real lists must come from ICT; the Main Backend treats them as opaque text.
    CONSTRAINT chk_academic_status CHECK (academic_status IN
        ('ACTIVE','PROBATION','SUSPENDED','DISMISSED','WITHDRAWN','GRADUATED')),
    CONSTRAINT chk_registration_status CHECK (registration_status IN ('REGISTERED','NOT_REGISTERED')),
    CONSTRAINT chk_student_id_format CHECK (student_id ~ '^[A-Z0-9/]{1,30}$')
);
COMMENT ON TABLE students IS 'DEMO DATA ONLY: fictional students for the Mock Registrar';
