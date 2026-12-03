package com.dbu.noncafe.integration.registrar;

import java.util.Optional;

public interface RegistrarClient {
    /**
     * @return the student, or empty if the Registrar positively says the student does not exist
     * @throws com.dbu.noncafe.common.RegistrarUnavailableException on timeout, network error or any unexpected
     *         answer. A failure is NEVER reported as "not found" and never as a successful lookup.
     */
    Optional<RegistrarStudent> findByStudentId(String studentId);
}
