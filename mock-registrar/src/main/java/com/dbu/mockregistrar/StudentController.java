package com.dbu.mockregistrar;

import jakarta.validation.Valid;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/students")
public class StudentController {
    private final StudentRepository repository;
    private final DemoState state;

    public StudentController(StudentRepository repository, DemoState state) {
        this.repository = repository;
        this.state = state;
    }

    /** 200 record | 404 {"error":"student_not_found"} | 503 during a simulated outage | 400 bad request | 401 bad key. */
    @PostMapping("/lookup")
    public ResponseEntity<?> lookup(@Valid @RequestBody LookupRequest request) {
        if (state.outage()) {
            return ResponseEntity.status(503).body(Map.of("error", "service_unavailable"));
        }
        String id = request.studentId().trim().toUpperCase(Locale.ROOT);
        return repository.findById(id)
                .<ResponseEntity<?>>map(s -> ResponseEntity.ok(StudentResponse.from(s)))
                .orElseGet(() -> ResponseEntity.status(404).body(Map.of("error", "student_not_found")));
    }
}
