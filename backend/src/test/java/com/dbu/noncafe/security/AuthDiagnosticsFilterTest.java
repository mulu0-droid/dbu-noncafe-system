package com.dbu.noncafe.security;

import static org.junit.jupiter.api.Assertions.*;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class AuthDiagnosticsFilterTest {
    private final Logger logger = (Logger) LoggerFactory.getLogger(AuthDiagnosticsFilter.class);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    @BeforeEach
    void attach() { appender.start(); logger.addAppender(appender); }

    @AfterEach
    void detach() { logger.detachAppender(appender); }

    @Test
    void logsOnlyYesNoFacts_neverTokensOrSessionValues() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/auth/verify-otp");
        req.setCookies(new Cookie("XSRF-TOKEN", "TOKENVALUE123"), new Cookie("DBU_SESSION", "SESSIONVALUE456"));
        req.addHeader("X-XSRF-TOKEN", "TOKENVALUE123");
        new AuthDiagnosticsFilter().doFilter(req, new MockHttpServletResponse(), new MockFilterChain());

        String line = appender.list.get(0).getFormattedMessage();
        assertTrue(line.contains("AUTH-REQ POST /api/v1/auth/verify-otp"));
        assertTrue(line.contains("xsrfCookie=true") && line.contains("xsrfHeader=true") && line.contains("tokensMatch=true") && line.contains("sessionCookie=true"));
        assertFalse(line.contains("TOKENVALUE123"));
        assertFalse(line.contains("SESSIONVALUE456"));
    }

    @Test
    void reportsAMissingHeaderAndAMissingCookie() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/auth/start");
        new AuthDiagnosticsFilter().doFilter(req, new MockHttpServletResponse(), new MockFilterChain());
        String line = appender.list.get(0).getFormattedMessage();
        assertTrue(line.contains("xsrfCookie=false") && line.contains("xsrfHeader=false") && line.contains("tokensMatch=false") && line.contains("sessionCookie=false"));
    }

    @Test
    void ignoresRequestsOutsideTheSignInEndpoints() throws Exception {
        new AuthDiagnosticsFilter().doFilter(new MockHttpServletRequest("GET", "/api/v1/students/me"), new MockHttpServletResponse(), new MockFilterChain());
        assertTrue(appender.list.isEmpty());
    }
}
