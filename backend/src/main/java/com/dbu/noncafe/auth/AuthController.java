package com.dbu.noncafe.auth;

import com.dbu.noncafe.audit.AuditService;
import com.dbu.noncafe.security.AuthenticatedUser;
import com.dbu.noncafe.security.SessionService;
import com.dbu.noncafe.student.StudentDto;
import com.dbu.noncafe.student.StudentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Thin controller: parse, validate, delegate. No business logic here. */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication")
public class AuthController {
    private final AuthService authService;
    private final SessionService sessions;
    private final AuditService audit;
    private final StudentService students;

    public AuthController(AuthService authService, SessionService sessions, AuditService audit, StudentService students) {
        this.authService = authService;
        this.sessions = sessions;
        this.audit = audit;
        this.students = students;
    }

    @GetMapping("/csrf")
    @Operation(summary = "Optional: returns the CSRF token. The XSRF-TOKEN cookie is also set on every response.")
    public CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getHeaderName(), token.getToken());
    }

    @PostMapping("/start")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Start sign-in with a university ID. Same answer and timing for every ID; a code is emailed only if the record qualifies.")
    @ApiResponse(responseCode = "202", description = "Accepted. Does NOT confirm the ID exists or that an email was sent.")
    @ApiResponse(responseCode = "422", description = "VALIDATION_ERROR (malformed ID)")
    @ApiResponse(responseCode = "429", description = "RATE_LIMITED (per IP, or server busy; never per ID)")
    public StartResult start(@Valid @RequestBody StartAuthRequest body, HttpServletRequest req) {
        return authService.requestOtp(body.universityId(), req.getRemoteAddr(), false);
    }

    @PostMapping("/resend-otp")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Request a new code. Cooldown and hourly limits apply silently; the answer is identical either way.")
    @ApiResponse(responseCode = "202", description = "Accepted")
    @ApiResponse(responseCode = "429", description = "RATE_LIMITED")
    public StartResult resend(@Valid @RequestBody StartAuthRequest body, HttpServletRequest req) {
        return authService.requestOtp(body.universityId(), req.getRemoteAddr(), true);
    }

    @PostMapping("/verify-otp")
    @Operation(summary = "Verify the emailed code. On success a secure session cookie is set.")
    @ApiResponse(responseCode = "200", description = "Authenticated; Set-Cookie: DBU_SESSION (HttpOnly, SameSite)")
    @ApiResponse(responseCode = "400", description = "OTP_INVALID (also used for expired/used/locked unless detailed errors are enabled)")
    @ApiResponse(responseCode = "429", description = "RATE_LIMITED with Retry-After")
    public StudentDto verify(@Valid @RequestBody VerifyOtpRequest body, HttpServletRequest req, HttpServletResponse res) {
        AuthenticatedUser user = authService.verify(body.universityId(), body.code(), req.getRemoteAddr());
        sessions.establish(user, req, res);
        return students.sessionStub(user.studentId());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "End the session on the server.")
    public void logout(@AuthenticationPrincipal AuthenticatedUser user, HttpServletRequest req) {
        if (user != null) {
            audit.record("STUDENT", user.studentId(), "LOGOUT", "SUCCESS", null, req.getRemoteAddr());
        }
        sessions.terminate(req);
    }
}
