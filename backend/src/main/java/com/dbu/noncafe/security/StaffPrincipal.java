package com.dbu.noncafe.security;

import java.io.Serializable;
import java.util.UUID;
import org.springframework.security.core.AuthenticatedPrincipal;

/** The signed-in staff member, kept in the server-side session. No password or personal data beyond a display name. */
public record StaffPrincipal(UUID id, String username, String displayName, String role, boolean mustChangePassword)
        implements Serializable, AuthenticatedPrincipal {
    private static final long serialVersionUID = 1L;

    @Override
    public String getName() {
        return username;
    }

    public StaffPrincipal withPasswordChanged() {
        return new StaffPrincipal(id, username, displayName, role, false);
    }

    public boolean hasRole(String... roles) {
        for (String r : roles) {
            if (r.equals(role)) {
                return true;
            }
        }
        return false;
    }
}
