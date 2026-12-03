-- SAMPLE ONLY. This is NOT DBU's real schema. Real table/column names must come from ICT.
CREATE TABLE SampleStudents (
    StudentId      VARCHAR(32)  PRIMARY KEY,
    FullName       VARCHAR(150) NOT NULL,
    Department     VARCHAR(100) NOT NULL,
    OfficialEmail  VARCHAR(150) NOT NULL,
    AcademicStatus VARCHAR(30)  NOT NULL
);
-- For the real DB, ICT should create a READ-ONLY database user (SELECT only),
-- ideally on a VIEW that exposes just these five columns.
