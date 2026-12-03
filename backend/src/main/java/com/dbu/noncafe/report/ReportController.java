package com.dbu.noncafe.report;

import com.dbu.noncafe.security.StaffPrincipal;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/reports")
@Tag(name = "Finance reports")
public class ReportController {
    public record GenerateRequest(String periodId) {}

    public record SubmitRequest(String note) {}

    private final ReportService service;

    public ReportController(ReportService service) {
        this.service = service;
    }

    @GetMapping
    public List<ReportService.ReportDto> list(@AuthenticationPrincipal StaffPrincipal a) {
        return service.list(a);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReportService.ReportDto generate(@AuthenticationPrincipal StaffPrincipal a, @RequestBody GenerateRequest body,
                                            HttpServletRequest req) {
        return service.generate(a, body.periodId(), req.getRemoteAddr());
    }

    @GetMapping("/{id}")
    public ReportService.ReportDetail get(@AuthenticationPrincipal StaffPrincipal a, @PathVariable String id) {
        return service.get(a, id);
    }

    @GetMapping("/{id}/excel")
    public ResponseEntity<byte[]> excel(@AuthenticationPrincipal StaffPrincipal a, @PathVariable String id, HttpServletRequest req) {
        return file(service.excel(a, id, req.getRemoteAddr()));
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@AuthenticationPrincipal StaffPrincipal a, @PathVariable String id, HttpServletRequest req) {
        return file(service.pdf(a, id, req.getRemoteAddr()));
    }

    @PostMapping("/{id}/submit")
    public ReportService.ReportDto submit(@AuthenticationPrincipal StaffPrincipal a, @PathVariable String id,
                                          @RequestBody(required = false) SubmitRequest body, HttpServletRequest req) {
        return service.submit(a, id, body == null ? null : body.note(), req.getRemoteAddr());
    }

    private static ResponseEntity<byte[]> file(ReportService.FileContent c) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(c.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(c.filename()).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(c.bytes());
    }
}
