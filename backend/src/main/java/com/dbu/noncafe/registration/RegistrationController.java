package com.dbu.noncafe.registration;

import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.ErrorCode;
import com.dbu.noncafe.eligibility.EligibilityDto;
import com.dbu.noncafe.eligibility.EligibilityService;
import com.dbu.noncafe.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Student endpoints. The student is always the signed-in user from the session; no ID is ever read from the request. */
@RestController
@RequestMapping("/api/v1/registrations")
@Tag(name = "Registrations (student)")
public class RegistrationController {
    private final RegistrationService service;
    private final EligibilityService eligibility;

    public RegistrationController(RegistrationService service, EligibilityService eligibility) {
        this.service = service;
        this.eligibility = eligibility;
    }

    @GetMapping("/eligibility")
    @Operation(summary = "Am I eligible to apply now? (outage -> UNAVAILABLE, never a guess)")
    public EligibilityDto eligibility(@AuthenticationPrincipal AuthenticatedUser user) {
        return EligibilityDto.from(eligibility.check(user.studentId()));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Submit the application (multipart). Requires Idempotency-Key; a repeated key returns the first result.")
    @ApiResponse(responseCode = "201", description = "Created: {reference, bankVerification}")
    @ApiResponse(responseCode = "200", description = "Idempotent replay of an earlier identical submission")
    @ApiResponse(responseCode = "403", description = "STUDENT_INELIGIBLE")
    @ApiResponse(responseCode = "409", description = "DUPLICATE, PERIOD_CLOSED or TERMS_OUTDATED")
    @ApiResponse(responseCode = "422", description = "NETWORK_INVALID, PHONE_INVALID, BANK_INVALID, TERMS_REQUIRED, FILE_REJECTED")
    public ResponseEntity<SubmitResultDto> submit(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestParam(value = "network", required = false) String network,
            @RequestParam(value = "phone", required = false) String phone,
            @RequestParam(value = "bankAccountNumber", required = false) String bankAccountNumber,
            @RequestParam(value = "termsVersion", required = false) String termsVersion,
            @RequestParam(value = "documents", required = false) List<MultipartFile> documents,
            HttpServletRequest req) {
        RegistrationService.Outcome o = service.submit(user.studentId(),
                new SubmitCommand(network, phone, bankAccountNumber, termsVersion, idempotencyKey, documents),
                req.getRemoteAddr());
        return ResponseEntity.status(o.replayed() ? HttpStatus.OK : HttpStatus.CREATED).body(o.result());
    }

    @GetMapping("/me")
    @Operation(summary = "My application and its history (404 NOT_FOUND if I have none)")
    public MyRegistrationDto mine(@AuthenticationPrincipal AuthenticatedUser user) {
        return service.my(user.studentId()).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
    }

    @PutMapping(value = "/me", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Resubmit after staff requested a correction (status goes back to PENDING)")
    public SubmitResultDto resubmit(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(value = "network", required = false) String network,
            @RequestParam(value = "phone", required = false) String phone,
            @RequestParam(value = "bankAccountNumber", required = false) String bankAccountNumber,
            @RequestParam(value = "termsVersion", required = false) String termsVersion,
            @RequestParam(value = "documents", required = false) List<MultipartFile> documents,
            HttpServletRequest req) {
        return service.resubmit(user.studentId(),
                new SubmitCommand(network, phone, bankAccountNumber, termsVersion, null, documents), req.getRemoteAddr());
    }
}
