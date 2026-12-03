package com.dbu.noncafe.integration.registrar;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * The only student data we accept from the Registrar. Official data is never copied into our database.
 * Field set follows docs/REGISTRAR_API_CONTRACT.md (a PROPOSAL until ICT confirms the real API).
 * academicStatus / registrationStatus are opaque strings to us: which values qualify is configuration, not code.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RegistrarStudent(String studentId, String fullName, String department, String faculty,
                               Integer academicYear, String officialEmail,
                               String academicStatus, String registrationStatus) {

    /** Keep personal data out of logs even if someone logs the whole object by mistake. */
    @Override
    public String toString() {
        return "RegistrarStudent[studentId=" + studentId + "]";
    }
}
