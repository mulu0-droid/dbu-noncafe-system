package com.dbu.noncafe.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Spring Security 6 creates the CSRF token lazily, so the XSRF-TOKEN cookie would not exist before the first POST.
 * The frontend's first POST is /auth/start and it never fetches a token first. Touching the token on EVERY response
 * (including the 401 of the page-load GET /students/me) makes sure the cookie is already there.
 * Not a Spring bean on purpose (it would be registered twice); built in SecurityConfig.
 */
public class CsrfCookieFilter extends OncePerRequestFilter {
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        if (token != null) {
            token.getToken(); // reading it forces the repository to write the cookie
        }
        chain.doFilter(request, response);
    }
}
