package com.dbu.noncafe.review;

import com.dbu.noncafe.security.StaffPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Thin staff endpoints; ALL permission logic lives in ReviewService (and route rules in SecurityConfig). */
@RestController
@RequestMapping("/api/v1/admin/registrations")
@Tag(name = "Registrations (staff)")
public class AdminRegistrationController {
    private final ReviewService service;

    public AdminRegistrationController(ReviewService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Application queue (CAFE_EMPLOYEE, CAFE_MANAGER; FINANCE_EMPLOYEE sees approved only, if enabled)")
    public ReviewDtos.PageDto<ReviewDtos.QueueItem> list(@AuthenticationPrincipal StaffPrincipal actor,
                                                         @RequestParam(required = false) String status,
                                                         @RequestParam(required = false) String q,
                                                         @RequestParam(defaultValue = "0") int page,
                                                         @RequestParam(defaultValue = "20") int size) {
        return service.list(actor, status, q, page, size);
    }

    @GetMapping("/{id}")
    public ReviewDtos.Detail detail(@AuthenticationPrincipal StaffPrincipal actor, @PathVariable String id,
                                    HttpServletRequest req) {
        return service.detail(actor, id, req.getRemoteAddr());
    }

    @GetMapping("/{id}/documents/{documentId}")
    @Operation(summary = "Download a document (cafe staff only; every download is audited)")
    public ResponseEntity<byte[]> document(@AuthenticationPrincipal StaffPrincipal actor, @PathVariable String id,
                                           @PathVariable String documentId, HttpServletRequest req) {
        ReviewDtos.DocumentContent c = service.document(actor, id, documentId, req.getRemoteAddr());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(c.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(c.filename()).build().toString()) // never rendered inline
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(c.bytes());
    }

    @PostMapping("/{id}/request-correction")
    public ReviewDtos.Detail requestCorrection(@AuthenticationPrincipal StaffPrincipal actor, @PathVariable String id,
                                               @Valid @RequestBody ReviewDtos.CorrectionRequest body, HttpServletRequest req) {
        return service.requestCorrection(actor, id, body.reason(), req.getRemoteAddr());
    }

    @PatchMapping("/{id}/decision")
    @Operation(summary = "Approve or reject. CAFE_MANAGER, or a CAFE_EMPLOYEE with an active, audited delegation.")
    public ReviewDtos.Detail decide(@AuthenticationPrincipal StaffPrincipal actor, @PathVariable String id,
                                    @Valid @RequestBody ReviewDtos.DecisionRequest body, HttpServletRequest req) {
        return service.decide(actor, id, body.decision(), body.reason(), req.getRemoteAddr());
    }

    @PostMapping("/{id}/sync/retry")
    @Operation(summary = "Retry a failed Cafe update (same job, same idempotency key: cannot duplicate)")
    public ReviewDtos.Detail retrySync(@AuthenticationPrincipal StaffPrincipal actor, @PathVariable String id,
                                       HttpServletRequest req) {
        return service.retrySync(actor, id, req.getRemoteAddr());
    }

    @PatchMapping("/{id}/bank-verification")
    @Operation(summary = "FINANCE_EMPLOYEE sets the bank verification outcome (only if Finance access is enabled)")
    public ReviewDtos.Detail bank(@AuthenticationPrincipal StaffPrincipal actor, @PathVariable String id,
                                  @Valid @RequestBody ReviewDtos.BankRequest body, HttpServletRequest req) {
        return service.setBankVerification(actor, id, body.outcome(), req.getRemoteAddr());
    }
}
