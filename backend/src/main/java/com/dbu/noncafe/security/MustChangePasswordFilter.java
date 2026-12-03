package com.dbu.noncafe.security;

import com.dbu.noncafe.common.ErrorCode;
import com.dbu.noncafe.common.ErrorResponses;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** A staff member with a temporary password may ONLY change the password or sign out. Everything else is refused (403). */
public class MustChangePasswordFilter extends OncePerRequestFilter {
    private static final Set<String> ALLOWED = Set.of("/api/v1/staff/me", "/api/v1/staff/me/password", "/api/v1/staff/auth/logout");
    private final ObjectMapper mapper;

    public MustChangePasswordFilter(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a != null && a.getPrincipal() instanceof StaffPrincipal sp && sp.mustChangePassword()
                && !ALLOWED.contains(req.getRequestURI())) {
            ErrorResponses.write(res, mapper, ErrorCode.PASSWORD_CHANGE_REQUIRED, req.getRequestURI());
            return;
        }
        chain.doFilter(req, res);
    }
}
