package com.dbu.noncafe.integration;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.dbu.noncafe.cafe.CafeSyncService;
import com.dbu.noncafe.integration.registrar.RegistrarStudent;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * The whole lifecycle through the real HTTP layer and a real database:
 * student ID -> emailed code -> session -> eligibility -> terms -> submit (encrypted upload) -> duplicate refused ->
 * staff sign-in (password + emailed code) -> correction request -> student resubmits -> manager approves ->
 * Cafe sync (idempotent) -> Finance report (Excel + PDF) -> Finance and ICT see only what their role allows.
 * NOT YET EXECUTED by the author: run it with Docker available (mvn verify).
 */
class FullFlowIntegrationTest extends IntegrationTestBase {
    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;
    private static final String STAFF_PASSWORD = "Demo-Passw0rd-Test-1";

    @Autowired MockMvc mvc;
    @Autowired CafeSyncService cafeSync;

    private final AtomicReference<String> lastCode = new AtomicReference<>();

    @BeforeEach
    void wireOutsideWorld() {
        when(registrar.findByStudentId("DEMO0001")).thenReturn(Optional.of(new RegistrarStudent("DEMO0001", "Selam Tadesse",
                "Computer Science", "Faculty of Computing", 3, "demo0001@students.demo.invalid", "ACTIVE", "REGISTERED")));
        doAnswer(inv -> { lastCode.set(inv.getArgument(1)); return null; }).when(emailSender).sendOtp(any(), any(), any());
    }

    private static byte[] pdf() { return "%PDF-1.4\n1 0 obj <<>> endobj\n%%EOF".getBytes(StandardCharsets.ISO_8859_1); }

    private Cookie studentLogin() throws Exception {
        lastCode.set(null);
        mvc.perform(post("/api/v1/auth/start").with(csrf()).contentType(JSON).content("{\"universityId\":\"DEMO0001\"}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isAccepted());
        await().atMost(Duration.ofSeconds(10)).until(() -> lastCode.get() != null); // the email is sent in the background
        MvcResult r = mvc.perform(post("/api/v1/auth/verify-otp").with(csrf()).contentType(JSON)
                        .content("{\"universityId\":\"DEMO0001\",\"code\":\"" + lastCode.get() + "\"}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()).andReturn();
        Cookie session = r.getResponse().getCookie("DBU_SESSION");
        assertNotNull(session, "a session cookie must be set after a correct code");
        return session;
    }

    private Cookie staffLogin(String username) throws Exception {
        lastCode.set(null);
        mvc.perform(post("/api/v1/staff/auth/login").with(csrf()).contentType(JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + STAFF_PASSWORD + "\"}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isAccepted());
        assertNotNull(lastCode.get(), "the code must be emailed after a correct password");
        MvcResult r = mvc.perform(post("/api/v1/staff/auth/verify").with(csrf()).contentType(JSON)
                        .content("{\"username\":\"" + username + "\",\"code\":\"" + lastCode.get() + "\"}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk()).andReturn();
        return r.getResponse().getCookie("DBU_SESSION");
    }

    private int status(org.springframework.test.web.servlet.RequestBuilder b) throws Exception {
        return mvc.perform(b).andReturn().getResponse().getStatus();
    }

    private String body(org.springframework.test.web.servlet.RequestBuilder b) throws Exception {
        return mvc.perform(b).andReturn().getResponse().getContentAsString();
    }

    private org.springframework.test.web.servlet.RequestBuilder submit(Cookie s, String key, String phone) {
        var b = multipart("/api/v1/registrations").file(new MockMultipartFile("documents", "id.pdf", "application/pdf", pdf()))
                .param("network", "ETHIO_TELECOM").param("phone", phone).param("bankAccountNumber", "1000123456789")
                .param("termsVersion", "1").header("Idempotency-Key", key).with(csrf()).cookie(s);
        return b;
    }

    @Test
    void wholeLifecycle() throws Exception {
        // ---- student signs in; unknown IDs get exactly the same answer as known ones
        String known = body(post("/api/v1/auth/start").with(csrf()).contentType(JSON).content("{\"universityId\":\"DEMO0001\"}"));
        String unknown = body(post("/api/v1/auth/start").with(csrf()).contentType(JSON).content("{\"universityId\":\"DEMO9999\"}"));
        assertEquals(known, unknown);
        Cookie student = studentLogin();
        assertEquals(401, status(get("/api/v1/students/me")));                      // no cookie, no data
        assertTrue(body(get("/api/v1/students/me").cookie(student)).contains("Selam Tadesse"));
        assertTrue(body(get("/api/v1/registrations/eligibility").cookie(student)).contains("\"ELIGIBLE\""));
        assertEquals("1", JsonPath.read(body(get("/api/v1/terms/current").cookie(student)), "$.version"));

        // ---- submit; the same Idempotency-Key replays; a different key is a duplicate
        String key = UUID.randomUUID().toString();
        MvcResult created = mvc.perform(submit(student, key, "0912345678")).andReturn();
        assertEquals(201, created.getResponse().getStatus());
        String reference = JsonPath.read(created.getResponse().getContentAsString(), "$.reference");
        assertEquals("FINANCE_REVIEW", JsonPath.read(created.getResponse().getContentAsString(), "$.bankVerification"));
        MvcResult replay = mvc.perform(submit(student, key, "0912345678")).andReturn();
        assertEquals(200, replay.getResponse().getStatus());
        assertEquals(reference, JsonPath.read(replay.getResponse().getContentAsString(), "$.reference"));
        assertEquals(409, mvc.perform(submit(student, UUID.randomUUID().toString(), "0912345678")).andReturn().getResponse().getStatus());
        assertEquals(422, mvc.perform(submit(student, UUID.randomUUID().toString(), "0123")).andReturn().getResponse().getStatus());
        assertTrue(body(get("/api/v1/registrations/me").cookie(student)).contains("\"PENDING\""));
        assertFalse(body(get("/api/v1/registrations/me").cookie(student)).contains("1000123456789")); // masked for the student

        // ---- staff: employee requests a correction, student fixes, manager approves
        Cookie employee = staffLogin("demo.employee");
        String list = body(get("/api/v1/admin/registrations?status=PENDING").cookie(employee));
        String id = JsonPath.read(list, "$.items[?(@.reference=='" + reference + "')].id[0]");
        assertEquals(403, status(patch("/api/v1/admin/registrations/" + id + "/decision").with(csrf()).cookie(employee)
                .contentType(JSON).content("{\"decision\":\"APPROVE\"}"))); // employees cannot approve without a delegation
        assertEquals(200, status(post("/api/v1/admin/registrations/" + id + "/request-correction").with(csrf()).cookie(employee)
                .contentType(JSON).content("{\"reason\":\"Please upload a clearer ID photo\"}")));
        assertTrue(body(get("/api/v1/registrations/me").cookie(student)).contains("CORRECTION_REQUIRED"));
        var fix = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart(org.springframework.http.HttpMethod.PUT, "/api/v1/registrations/me")
                .param("network", "ETHIO_TELECOM").param("phone", "0987654321").param("bankAccountNumber", "1000123456789")
                .param("termsVersion", "1").with(csrf()).cookie(student);
        assertEquals(200, status(fix));
        assertTrue(body(get("/api/v1/registrations/me").cookie(student)).contains("\"PENDING\""));

        Cookie manager = staffLogin("demo.manager");
        assertEquals(200, status(patch("/api/v1/admin/registrations/" + id + "/decision").with(csrf()).cookie(manager)
                .contentType(JSON).content("{\"decision\":\"APPROVE\",\"reason\":\"documents ok\"}")));
        assertEquals(409, status(patch("/api/v1/admin/registrations/" + id + "/decision").with(csrf()).cookie(manager)
                .contentType(JSON).content("{\"decision\":\"REJECT\",\"reason\":\"changed my mind\"}"))); // already decided

        // ---- Cafe sync: nothing is "ALLOWED" until the adapter confirms; running it twice grants once
        assertTrue(body(get("/api/v1/registrations/me").cookie(student)).contains("UPDATE_PENDING"));
        cafeSync.processDue();
        cafeSync.processDue();
        String mine = body(get("/api/v1/registrations/me").cookie(student));
        assertTrue(mine.contains("\"APPROVED\"") && mine.contains("\"ALLOWED\""));
        String notifications = body(get("/api/v1/notifications").cookie(student));
        assertTrue(notifications.contains("APPROVED") && notifications.contains("NON_CAFE_ACTIVE"));

        // ---- Finance report: Excel and PDF from the same frozen rows
        String periodId = JsonPath.read(body(get("/api/v1/admin/periods").cookie(manager)), "$[0].id");
        MvcResult gen = mvc.perform(post("/api/v1/admin/reports").with(csrf()).cookie(manager).contentType(JSON)
                .content("{\"periodId\":\"" + periodId + "\"}")).andReturn();
        assertEquals(201, gen.getResponse().getStatus());
        String reportId = JsonPath.read(gen.getResponse().getContentAsString(), "$.id");
        MvcResult xlsx = mvc.perform(get("/api/v1/admin/reports/" + reportId + "/excel").cookie(manager)).andReturn();
        assertEquals(200, xlsx.getResponse().getStatus());
        assertTrue(xlsx.getResponse().getContentAsByteArray().length > 1000);
        MvcResult pdfRes = mvc.perform(get("/api/v1/admin/reports/" + reportId + "/pdf").cookie(manager)).andReturn();
        assertEquals(200, pdfRes.getResponse().getStatus());
        assertTrue(new String(pdfRes.getResponse().getContentAsByteArray(), 0, 4, StandardCharsets.ISO_8859_1).equals("%PDF"));

        // ---- Finance sees the report only once submitted, ICT admin never sees applications, audit has the story
        Cookie finance = staffLogin("demo.finance");
        assertEquals(404, status(get("/api/v1/admin/reports/" + reportId).cookie(finance)));
        assertEquals(200, status(post("/api/v1/admin/reports/" + reportId + "/submit").with(csrf()).cookie(manager).contentType(JSON).content("{\"note\":\"sent\"}")));
        assertEquals(200, status(get("/api/v1/admin/reports/" + reportId).cookie(finance)));
        assertTrue(body(get("/api/v1/admin/registrations/" + id).cookie(finance)).contains("1000123456789")); // full number for Finance only
        assertTrue(body(get("/api/v1/admin/registrations/" + id).cookie(manager)).contains("*********6789"));
        Cookie ict = staffLogin("demo.ict");
        assertEquals(403, status(get("/api/v1/admin/registrations").cookie(ict)));
        String audit = body(get("/api/v1/admin/audit?size=100").cookie(ict));
        for (String action : List.of("REGISTRATION_SUBMITTED", "CORRECTION_REQUESTED", "REGISTRATION_APPROVED", "REPORT_GENERATED", "REPORT_SUBMITTED", "DECISION_DENIED")) {
            assertTrue(audit.contains(action), "audit log should contain " + action);
        }
    }

    @Test
    void wrongPasswordAndWrongCodeAreRefused() throws Exception {
        assertEquals(401, status(post("/api/v1/staff/auth/login").with(csrf()).contentType(JSON)
                .content("{\"username\":\"demo.manager\",\"password\":\"not-the-password-1\"}")));
        assertEquals(400, status(post("/api/v1/auth/verify-otp").with(csrf()).contentType(JSON)
                .content("{\"universityId\":\"DEMO0001\",\"code\":\"000000\"}")));
    }
}
