package com.dbu.mockregistrar;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest
@Import({ApiKeyInterceptor.class, WebConfig.class, DemoState.class, DemoController.class, ApiExceptionHandler.class})
@TestPropertySource(properties = "registrar.api-key=test-only-key-test-only-key-123")
class StudentControllerTest {
    private static final String KEY = "test-only-key-test-only-key-123";

    @Autowired MockMvc mvc;
    @MockBean StudentRepository repository;

    private Student demo() {
        return new Student("DEMO0001", "Selam Tadesse", "demo0001@students.demo.invalid", "Computer Science",
                "Faculty of Computing", 3, "ACTIVE", "REGISTERED");
    }

    private String body(String id) { return "{\"studentId\":\"" + id + "\"}"; }

    @Test
    void knownStudent_returns200WithTheFullRecord() throws Exception {
        when(repository.findById("DEMO0001")).thenReturn(Optional.of(demo()));
        mvc.perform(post("/api/v1/students/lookup").header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(body("demo0001"))) // lower case is normalised
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentId").value("DEMO0001"))
                .andExpect(jsonPath("$.officialEmail").value("demo0001@students.demo.invalid"))
                .andExpect(jsonPath("$.academicStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.registrationStatus").value("REGISTERED"))
                .andExpect(jsonPath("$.faculty").value("Faculty of Computing"));
    }

    @Test
    void unknownStudent_returns404WithExplicitBody() throws Exception {
        when(repository.findById("DEMO9999")).thenReturn(Optional.empty());
        mvc.perform(post("/api/v1/students/lookup").header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(body("DEMO9999")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("student_not_found"));
    }

    @Test
    void missingOrWrongKey_returns401() throws Exception {
        mvc.perform(post("/api/v1/students/lookup").contentType(MediaType.APPLICATION_JSON).content(body("DEMO0001")))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/students/lookup").header("X-Api-Key", "wrong")
                        .contentType(MediaType.APPLICATION_JSON).content(body("DEMO0001")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void malformedId_returns400() throws Exception {
        mvc.perform(post("/api/v1/students/lookup").header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(body("bad id!")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_request"));
    }

    @Test
    void simulatedOutage_returns503_thenRecovers() throws Exception {
        when(repository.findById("DEMO0001")).thenReturn(Optional.of(demo()));
        mvc.perform(put("/demo/outage").header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":true}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/students/lookup").header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(body("DEMO0001")))
                .andExpect(status().isServiceUnavailable());
        mvc.perform(put("/demo/outage").header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":false}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/students/lookup").header("X-Api-Key", KEY)
                        .contentType(MediaType.APPLICATION_JSON).content(body("DEMO0001")))
                .andExpect(status().isOk());
    }
}
