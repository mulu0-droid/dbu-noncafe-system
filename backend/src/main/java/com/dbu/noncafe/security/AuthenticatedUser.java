package com.dbu.noncafe.security;

import java.io.Serializable;
import java.util.List;

/**
 * Who is logged in. Stored in the server-side session (so it must be Serializable).
 * Contains only an ID and roles; no personal data is kept in the session.
 */
public record AuthenticatedUser(String studentId, List<String> roles) implements Serializable {
    private static final long serialVersionUID = 1L;

    public static final String ROLE_STUDENT = "ROLE_STUDENT";
}
