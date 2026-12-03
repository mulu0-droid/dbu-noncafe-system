package com.dbu.noncafe.staff;

import com.dbu.noncafe.auth.StartResult;
import com.dbu.noncafe.security.SessionService;
import com.dbu.noncafe.security.StaffPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/staff")
@Tag(name = "Staff authentication")
public class StaffAuthController {
    private final StaffAuthService service;
    private final SessionService sessions;

    public StaffAuthController(StaffAuthService service, SessionService sessions) {
        this.service = service;
        this.sessions = sessions;
    }

    @PostMapping("/auth/login")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Step 1: username + password. If correct, a one-time code is emailed to the staff member.")
    @ApiResponse(responseCode = "202", description = "Password accepted, code sent")
    @ApiResponse(responseCode = "401", description = "INVALID_CREDENTIALS (unknown user, wrong password, disabled or locked: identical)")
    public StaffDtos.MfaStarted login(@Valid @RequestBody StaffDtos.LoginRequest body, HttpServletRequest req) {
        StartResult r = service.login(body.username(), body.password(), req.getRemoteAddr());
        return new StaffDtos.MfaStarted(true, r.expiresInSeconds(), r.resendAfterSeconds());
    }

    @PostMapping("/auth/verify")
    @Operation(summary = "Step 2: the emailed code. On success a secure session cookie is set.")
    public StaffDtos.StaffMe verify(@Valid @RequestBody StaffDtos.VerifyRequest body, HttpServletRequest req,
                                    HttpServletResponse res) {
        StaffPrincipal p = service.verify(body.username(), body.code(), req.getRemoteAddr());
        sessions.establish(p, req, res);
        return StaffDtos.StaffMe.from(p);
    }

    @PostMapping("/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest req) {
        sessions.terminate(req);
    }

    @GetMapping("/me")
    public StaffDtos.StaffMe me(@AuthenticationPrincipal StaffPrincipal p) {
        return StaffDtos.StaffMe.from(p);
    }

    @PostMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Change my password (required at first login)")
    public void changePassword(@AuthenticationPrincipal StaffPrincipal p,
                               @Valid @RequestBody StaffDtos.ChangePasswordRequest body,
                               HttpServletRequest req, HttpServletResponse res) {
        StaffPrincipal updated = service.changePassword(p, body.currentPassword(), body.newPassword(), req.getRemoteAddr());
        sessions.refresh(updated, req, res);
    }
}
