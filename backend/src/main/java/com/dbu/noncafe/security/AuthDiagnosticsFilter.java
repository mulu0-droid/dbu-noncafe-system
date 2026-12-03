package com.dbu.noncafe.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * One log line per sign-in request, so a failing browser flow can be diagnosed from the logs. It records ONLY yes/no facts
 * (is the CSRF cookie present, is the header present, do they match, is a session cookie present) and the result status.
 * It never logs a token, a cookie value, a code, a password or an email address.
 * Not a Spring bean on purpose (it would be registered twice); built in SecurityConfig.
 */
public class AuthDiagnosticsFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(AuthDiagnosticsFilter.class);
    private static final String SESSION_COOKIE = "DBU_SESSION";

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return !(uri.startsWith("/api/v1/auth/") || uri.startsWith("/api/v1/staff/auth/"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        long start = System.nanoTime();
        try {
            chain.doFilter(req, res);
        } finally {
            String cookieToken = cookie(req, "XSRF-TOKEN");
            String header = req.getHeader("X-XSRF-TOKEN");
            boolean match = cookieToken != null && cookieToken.equals(header);
            log.info("AUTH-REQ {} {} -> {} ({} ms) xsrfCookie={} xsrfHeader={} tokensMatch={} sessionCookie={}",
                    req.getMethod(), req.getRequestURI(), res.getStatus(), (System.nanoTime() - start) / 1_000_000,
                    cookieToken != null, header != null, match, cookie(req, SESSION_COOKIE) != null);
        }
    }

    private static String cookie(HttpServletRequest req, String name) {
        Cookie[] cookies = req.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie c : cookies) {
            if (name.equals(c.getName())) {
                return c.getValue();
            }
        }
        return null;
    }
}
