package com.dbu.noncafe.terms;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/terms")
@Tag(name = "Terms")
public class TermsController {
    private final TermsService service;

    public TermsController(TermsService service) {
        this.service = service;
    }

    @GetMapping("/current")
    @Operation(summary = "Current terms (students only). The student accepts a specific version when submitting.")
    public TermsDto current() {
        return service.current();
    }
}
