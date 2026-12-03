package com.dbu.noncafe.review;

import com.dbu.noncafe.security.StaffPrincipal;
import com.dbu.noncafe.staff.DelegationService;
import com.dbu.noncafe.staff.StaffAdminService;
import com.dbu.noncafe.staff.StaffDtos;
import com.dbu.noncafe.terms.TermsDto;
import com.dbu.noncafe.terms.TermsService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Staff configuration endpoints (periods, rules, Terms, delegations, accounts, audit). Role checks live in the services. */
@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Administration")
public class AdminConfigController {
    public record PublishTerms(String title, List<TermsDto.Section> sections, Map<String, TermsDto.Text> translations) {}

    private final AdminConfigService config;
    private final TermsService terms;
    private final DelegationService delegations;
    private final StaffAdminService staff;
    private final AuditQueryService auditQuery;

    public AdminConfigController(AdminConfigService config, TermsService terms, DelegationService delegations,
                                 StaffAdminService staff, AuditQueryService auditQuery) {
        this.config = config;
        this.terms = terms;
        this.delegations = delegations;
        this.staff = staff;
        this.auditQuery = auditQuery;
    }

    // ---- registration periods
    @GetMapping("/periods")
    public List<AdminConfigService.PeriodDto> periods(@AuthenticationPrincipal StaffPrincipal a) {
        return config.listPeriods(a);
    }

    @PostMapping("/periods")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminConfigService.PeriodDto createPeriod(@AuthenticationPrincipal StaffPrincipal a,
                                                     @RequestBody AdminConfigService.CreatePeriod body, HttpServletRequest req) {
        return config.createPeriod(a, body, req.getRemoteAddr());
    }

    @PostMapping("/periods/{id}/close")
    public AdminConfigService.PeriodDto closePeriod(@AuthenticationPrincipal StaffPrincipal a, @PathVariable String id,
                                                    HttpServletRequest req) {
        return config.closePeriodNow(a, id, req.getRemoteAddr());
    }

    // ---- eligibility rules
    @GetMapping("/eligibility-rules")
    public AdminConfigService.RulesDto rules(@AuthenticationPrincipal StaffPrincipal a) {
        return config.rules(a);
    }

    @PutMapping("/eligibility-rules")
    public AdminConfigService.RulesDto updateRules(@AuthenticationPrincipal StaffPrincipal a,
                                                   @RequestBody AdminConfigService.UpdateRules body, HttpServletRequest req) {
        return config.updateRules(a, body, req.getRemoteAddr());
    }

    // ---- terms
    @GetMapping("/terms")
    public List<TermsDto> allTerms(@AuthenticationPrincipal StaffPrincipal a) {
        requireReader(a);
        return terms.all();
    }

    @PostMapping("/terms")
    @ResponseStatus(HttpStatus.CREATED)
    public TermsDto publishTerms(@AuthenticationPrincipal StaffPrincipal a, @RequestBody PublishTerms body, HttpServletRequest req) {
        if (!a.hasRole(com.dbu.noncafe.security.Roles.CAFE_MANAGER)) {
            throw new com.dbu.noncafe.common.ApiException(com.dbu.noncafe.common.ErrorCode.FORBIDDEN);
        }
        return terms.publish(body.title(), body.sections(), body.translations(), a.username(), req.getRemoteAddr());
    }

    // ---- delegated approval (CAFE_MANAGER)
    @GetMapping("/delegations")
    public List<StaffDtos.DelegationRow> delegations(@AuthenticationPrincipal StaffPrincipal a) {
        return delegations.list(a);
    }

    @GetMapping("/delegations/employees")
    public List<DelegationService.EmployeeRow> delegableEmployees(@AuthenticationPrincipal StaffPrincipal a) {
        return delegations.employees(a);
    }

    @PostMapping("/delegations")
    @ResponseStatus(HttpStatus.CREATED)
    public StaffDtos.DelegationRow grant(@AuthenticationPrincipal StaffPrincipal a,
                                         @Valid @RequestBody StaffDtos.DelegationRequest body, HttpServletRequest req) {
        return delegations.grant(a, body, req.getRemoteAddr());
    }

    @DeleteMapping("/delegations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@AuthenticationPrincipal StaffPrincipal a, @PathVariable String id, HttpServletRequest req) {
        delegations.revoke(a, id, req.getRemoteAddr());
    }

    // ---- staff accounts (ICT_ADMIN)
    @GetMapping("/staff")
    public List<StaffDtos.StaffRow> staffList(@AuthenticationPrincipal StaffPrincipal a) {
        return staff.list(a);
    }

    @PostMapping("/staff")
    @ResponseStatus(HttpStatus.CREATED)
    public StaffDtos.StaffCreated createStaff(@AuthenticationPrincipal StaffPrincipal a,
                                              @Valid @RequestBody StaffDtos.CreateStaffRequest body, HttpServletRequest req) {
        return staff.create(a, body, req.getRemoteAddr());
    }

    @PatchMapping("/staff/{id}")
    public StaffDtos.StaffRow updateStaff(@AuthenticationPrincipal StaffPrincipal a, @PathVariable String id,
                                          @RequestBody StaffDtos.UpdateStaffRequest body, HttpServletRequest req) {
        return staff.update(a, id, body, req.getRemoteAddr());
    }

    @PostMapping("/staff/{id}/reset-password")
    public StaffDtos.StaffCreated resetPassword(@AuthenticationPrincipal StaffPrincipal a, @PathVariable String id,
                                                HttpServletRequest req) {
        return staff.resetPassword(a, id, req.getRemoteAddr());
    }

    // ---- audit
    @GetMapping("/audit")
    public ReviewDtos.PageDto<AuditQueryService.Entry> audit(@AuthenticationPrincipal StaffPrincipal a,
                                                             @RequestParam(required = false) String action,
                                                             @RequestParam(required = false) String actor,
                                                             @RequestParam(defaultValue = "0") int page,
                                                             @RequestParam(defaultValue = "50") int size) {
        return auditQuery.list(a, action, actor, page, size);
    }

    private static void requireReader(StaffPrincipal a) {
        if (!a.hasRole(com.dbu.noncafe.security.Roles.CAFE_MANAGER, com.dbu.noncafe.security.Roles.ICT_ADMIN)) {
            throw new com.dbu.noncafe.common.ApiException(com.dbu.noncafe.common.ErrorCode.FORBIDDEN);
        }
    }
}
