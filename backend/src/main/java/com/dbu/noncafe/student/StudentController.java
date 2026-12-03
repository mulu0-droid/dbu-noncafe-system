package com.dbu.noncafe.student;

import com.dbu.noncafe.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/students")
@Tag(name = "Student")
public class StudentController {
    private final StudentService service;

    public StudentController(StudentService service) {
        this.service = service;
    }

    /** The student ID comes from the server-side session, never from the request: no one can ask for another student. */
    @GetMapping("/me")
    @Operation(summary = "Profile of the signed-in student (requires session cookie)")
    @ApiResponse(responseCode = "200", description = "Student")
    @ApiResponse(responseCode = "401", description = "No valid session")
    @ApiResponse(responseCode = "503", description = "REGISTRAR_UNAVAILABLE")
    public StudentDto me(@AuthenticationPrincipal AuthenticatedUser user) {
        return service.profileOf(user.studentId());
    }
}
