package com.dbu.mockregistrar;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "students")
public class Student {
    @Id @Column(name = "student_id") private String studentId;
    @Column(name = "full_name") private String fullName;
    @Column(name = "university_email") private String universityEmail;
    private String department;
    private String faculty;
    @Column(name = "academic_year") private int academicYear;
    @Column(name = "academic_status") private String academicStatus;
    @Column(name = "registration_status") private String registrationStatus;
    @Column(name = "demo_record") private boolean demoRecord = true;

    protected Student() {}

    public Student(String studentId, String fullName, String universityEmail, String department, String faculty,
                   int academicYear, String academicStatus, String registrationStatus) {
        this.studentId = studentId;
        this.fullName = fullName;
        this.universityEmail = universityEmail;
        this.department = department;
        this.faculty = faculty;
        this.academicYear = academicYear;
        this.academicStatus = academicStatus;
        this.registrationStatus = registrationStatus;
    }

    public String getStudentId() { return studentId; }
    public String getFullName() { return fullName; }
    public String getUniversityEmail() { return universityEmail; }
    public String getDepartment() { return department; }
    public String getFaculty() { return faculty; }
    public int getAcademicYear() { return academicYear; }
    public String getAcademicStatus() { return academicStatus; }
    public String getRegistrationStatus() { return registrationStatus; }
}
