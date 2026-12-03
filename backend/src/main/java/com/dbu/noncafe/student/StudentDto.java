package com.dbu.noncafe.student;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Shape the frontend's `Student` type expects (src/types.ts). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record StudentDto(String id, String name, String role, String universityId, String department,
                         Integer year, String maskedEmail) {
    public static final String ROLE_STUDENT = "STUDENT";
}
