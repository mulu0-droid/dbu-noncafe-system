package com.dbu.mockregistrar;

/** Response contract: see docs/REGISTRAR_API_CONTRACT.md. officialEmail is null when none is on file. */
public record StudentResponse(String studentId, String fullName, String department, String faculty,
                              int academicYear, String officialEmail, String academicStatus,
                              String registrationStatus) {
    static StudentResponse from(Student s) {
        return new StudentResponse(s.getStudentId(), s.getFullName(), s.getDepartment(), s.getFaculty(),
                s.getAcademicYear(), s.getUniversityEmail(), s.getAcademicStatus(), s.getRegistrationStatus());
    }
}
