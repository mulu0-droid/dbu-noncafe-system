package com.dbu.noncafe.student;

import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.ErrorCode;
import com.dbu.noncafe.common.StudentIds;
import com.dbu.noncafe.integration.registrar.RegistrarClient;
import com.dbu.noncafe.integration.registrar.RegistrarStudent;
import org.springframework.stereotype.Service;

@Service
public class StudentService {
    private final RegistrarClient registrar;

    public StudentService(RegistrarClient registrar) {
        this.registrar = registrar;
    }

    /** Always fresh from the Registrar (the authority). We keep no copy of academic data. */
    public StudentDto profileOf(String universityId) {
        RegistrarStudent s = registrar.findByStudentId(universityId)
                .orElseThrow(() -> new ApiException(ErrorCode.STUDENT_NOT_FOUND));
        return new StudentDto(s.studentId(), s.fullName(), StudentDto.ROLE_STUDENT, s.studentId(),
                s.department(), s.academicYear(), StudentIds.maskEmail(s.officialEmail()));
    }

    /**
     * What /auth/verify-otp returns. Deliberately NOT a Registrar call: the OTP is consumed at that moment and a
     * Registrar outage must not burn a valid code. The frontend then calls GET /students/me and uses that fuller answer.
     */
    public StudentDto sessionStub(String universityId) {
        return new StudentDto(universityId, "", StudentDto.ROLE_STUDENT, universityId, "", null, null);
    }
}
