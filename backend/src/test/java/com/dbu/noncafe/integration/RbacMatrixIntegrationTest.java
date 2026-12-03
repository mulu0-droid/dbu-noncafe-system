package com.dbu.noncafe.integration;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import com.dbu.noncafe.security.AuthenticatedUser;
import com.dbu.noncafe.security.Roles;
import com.dbu.noncafe.security.StaffPrincipal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Every endpoint x every role, against the REAL security configuration. "DENY" must be HTTP 403 (route rule or service check);
 * "ALLOW" must not be 401/403 (it may be 404/422 because the test sends dummy ids). This is the proof that permissions are
 * enforced by the backend, not by the frontend.
 */
class RbacMatrixIntegrationTest extends IntegrationTestBase {
    @Autowired MockMvc mvc;

    private static final String ID = UUID.randomUUID().toString();
    private static final Set<String> ALL = Set.of(Roles.STUDENT, Roles.CAFE_EMPLOYEE, Roles.CAFE_MANAGER, Roles.FINANCE_EMPLOYEE, Roles.ICT_ADMIN);

    private record Case(HttpMethod method, String path, String body, Set<String> allowed) {}

    private static Case c(HttpMethod m, String path, String body, String... allowed) {
        return new Case(m, path, body, Set.of(allowed));
    }

    private static final List<Case> CASES = List.of(
            c(HttpMethod.GET, "/api/v1/admin/registrations", null, Roles.CAFE_EMPLOYEE, Roles.CAFE_MANAGER, Roles.FINANCE_EMPLOYEE),
            c(HttpMethod.GET, "/api/v1/admin/registrations/" + ID, null, Roles.CAFE_EMPLOYEE, Roles.CAFE_MANAGER, Roles.FINANCE_EMPLOYEE),
            c(HttpMethod.GET, "/api/v1/admin/registrations/" + ID + "/documents/" + ID, null, Roles.CAFE_EMPLOYEE, Roles.CAFE_MANAGER),
            c(HttpMethod.POST, "/api/v1/admin/registrations/" + ID + "/request-correction", "{\"reason\":\"please fix it\"}", Roles.CAFE_EMPLOYEE, Roles.CAFE_MANAGER),
            c(HttpMethod.PATCH, "/api/v1/admin/registrations/" + ID + "/decision", "{\"decision\":\"APPROVE\"}", Roles.CAFE_MANAGER), // employee: only with delegation
            c(HttpMethod.POST, "/api/v1/admin/registrations/" + ID + "/sync/retry", null, Roles.CAFE_MANAGER),
            c(HttpMethod.PATCH, "/api/v1/admin/registrations/" + ID + "/bank-verification", "{\"outcome\":\"VERIFIED\"}", Roles.FINANCE_EMPLOYEE),
            c(HttpMethod.GET, "/api/v1/admin/periods", null, Roles.CAFE_MANAGER, Roles.ICT_ADMIN),
            c(HttpMethod.POST, "/api/v1/admin/periods", "{\"name\":\"\"}", Roles.CAFE_MANAGER),
            c(HttpMethod.POST, "/api/v1/admin/periods/" + ID + "/close", null, Roles.CAFE_MANAGER),
            c(HttpMethod.GET, "/api/v1/admin/eligibility-rules", null, Roles.CAFE_MANAGER, Roles.ICT_ADMIN),
            c(HttpMethod.PUT, "/api/v1/admin/eligibility-rules", "{\"allowedAcademicStatuses\":[\"ACTIVE\"],\"minAcademicYear\":0}", Roles.CAFE_MANAGER),
            c(HttpMethod.GET, "/api/v1/admin/terms", null, Roles.CAFE_MANAGER, Roles.ICT_ADMIN),
            c(HttpMethod.POST, "/api/v1/admin/terms", "{\"title\":\"\"}", Roles.CAFE_MANAGER),
            c(HttpMethod.GET, "/api/v1/admin/delegations", null, Roles.CAFE_MANAGER),
            c(HttpMethod.POST, "/api/v1/admin/delegations", "{\"delegateId\":\"" + ID + "\",\"reason\":\"cover\",\"validUntil\":\"2099-01-01T00:00:00Z\"}", Roles.CAFE_MANAGER),
            c(HttpMethod.GET, "/api/v1/admin/staff", null, Roles.ICT_ADMIN),
            c(HttpMethod.POST, "/api/v1/admin/staff", "{\"username\":\"x\"}", Roles.ICT_ADMIN),
            c(HttpMethod.POST, "/api/v1/admin/staff/" + ID + "/reset-password", null, Roles.ICT_ADMIN),
            c(HttpMethod.GET, "/api/v1/admin/audit", null, Roles.CAFE_MANAGER, Roles.ICT_ADMIN),
            c(HttpMethod.GET, "/api/v1/admin/reports", null, Roles.CAFE_MANAGER, Roles.FINANCE_EMPLOYEE),
            c(HttpMethod.POST, "/api/v1/admin/reports", "{\"periodId\":\"" + ID + "\"}", Roles.CAFE_MANAGER), // finance: route open, service says 403
            c(HttpMethod.GET, "/api/v1/admin/reports/" + ID, null, Roles.CAFE_MANAGER, Roles.FINANCE_EMPLOYEE),
            c(HttpMethod.GET, "/api/v1/admin/demo/cafe", null, Roles.ICT_ADMIN),
            c(HttpMethod.GET, "/api/v1/students/me", null, Roles.STUDENT),
            c(HttpMethod.GET, "/api/v1/registrations/eligibility", null, Roles.STUDENT),
            c(HttpMethod.GET, "/api/v1/registrations/me", null, Roles.STUDENT),
            c(HttpMethod.GET, "/api/v1/terms/current", null, Roles.STUDENT),
            c(HttpMethod.GET, "/api/v1/notifications", null, Roles.STUDENT),
            c(HttpMethod.GET, "/api/v1/staff/me", null, Roles.CAFE_EMPLOYEE, Roles.CAFE_MANAGER, Roles.FINANCE_EMPLOYEE, Roles.ICT_ADMIN),
            c(HttpMethod.GET, "/api/v1/admin/does-not-exist", null)); // a route nobody listed is closed to everyone

    private static RequestPostProcessor as(String role) {
        Object principal = Roles.STUDENT.equals(role)
                ? new AuthenticatedUser("DEMO0001", List.of(AuthenticatedUser.ROLE_STUDENT))
                : new StaffPrincipal(UUID.randomUUID(), "user." + role.toLowerCase(), "User " + role, role, false);
        return authentication(UsernamePasswordAuthenticationToken.authenticated(principal, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private int status(Case c, RequestPostProcessor user) throws Exception {
        var req = request(c.method(), c.path());
        if (c.body() != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(c.body());
        }
        if (c.method() != HttpMethod.GET) {
            req.with(csrf());
        }
        if (user != null) {
            req.with(user);
        }
        return mvc.perform(req).andReturn().getResponse().getStatus();
    }

    @Test
    void everyEndpointIsOpenOnlyToItsRoles() throws Exception {
        StringBuilder failures = new StringBuilder();
        for (Case c : CASES) {
            for (String role : ALL) {
                int s = status(c, as(role));
                boolean allowed = c.allowed().contains(role);
                boolean ok = allowed ? (s != 401 && s != 403) : s == 403;
                if (!ok) {
                    failures.append(String.format("%s %s as %s -> %d (expected %s)%n", c.method(), c.path(), role, s, allowed ? "allowed" : "403"));
                }
            }
        }
        assertEquals("", failures.toString(), "Permission matrix violations:\n" + failures);
    }

    @Test
    void anonymousRequestsToProtectedRoutesGet401_notData() throws Exception {
        for (Case c : CASES) {
            assertEquals(401, status(c, null), c.method() + " " + c.path());
        }
    }
}
