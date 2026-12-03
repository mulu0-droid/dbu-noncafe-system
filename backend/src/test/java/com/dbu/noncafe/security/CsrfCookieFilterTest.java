package com.dbu.noncafe.security;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.csrf.CsrfToken;

class CsrfCookieFilterTest {
    @Test
    void readsTheTokenSoTheCookieIsWrittenEvenOnAn401() throws Exception {
        CsrfToken token = mock(CsrfToken.class);
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/students/me");
        req.setAttribute(CsrfToken.class.getName(), token);
        MockFilterChain chain = new MockFilterChain();

        new CsrfCookieFilter().doFilter(req, new MockHttpServletResponse(), chain);

        verify(token).getToken();
        assertNotNull(chain.getRequest()); // request continued down the chain
    }

    @Test
    void doesNothingWhenThereIsNoToken() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/x");
        MockFilterChain chain = new MockFilterChain();
        new CsrfCookieFilter().doFilter(req, new MockHttpServletResponse(), chain);
        assertNotNull(chain.getRequest());
    }
}
