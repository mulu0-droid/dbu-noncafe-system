package com.dbu.noncafe.security;

import com.dbu.noncafe.common.ErrorCode;
import com.dbu.noncafe.common.ErrorResponses;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Limits POSTs to /api/v1/auth/** per client IP. Behind a reverse proxy, enable FORWARD_HEADERS=native so
 * getRemoteAddr() is the real client; we never parse X-Forwarded-For ourselves because clients can fake it.
 * Not a Spring bean on purpose (a Filter bean would be registered twice); built in SecurityConfig.
 */
public class RateLimitFilter extends OncePerRequestFilter {
    private static final int RETRY_AFTER_SECONDS = 60;
    private final RateLimiter limiter;
    private final int perMinute;
    private final ObjectMapper mapper;

    public RateLimitFilter(RateLimiter limiter, int perMinute, ObjectMapper mapper) {
        this.limiter = limiter;
        this.perMinute = perMinute;
        this.mapper = mapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return !("POST".equals(request.getMethod())
                && (uri.startsWith("/api/v1/auth/") || uri.startsWith("/api/v1/staff/auth/")));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        if (limiter.tryAcquire("auth-ip:" + req.getRemoteAddr(), perMinute, Duration.ofMinutes(1))) {
            chain.doFilter(req, res);
        } else {
            org.slf4j.LoggerFactory.getLogger(RateLimitFilter.class).warn("Rate limit hit for {} (per-IP limit {}/min)", req.getRequestURI(), perMinute);
            ErrorResponses.write(res, mapper, ErrorCode.RATE_LIMITED, req.getRequestURI(), RETRY_AFTER_SECONDS);
        }
    }
}
