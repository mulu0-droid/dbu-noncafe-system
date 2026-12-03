package com.dbu.noncafe.eligibility;

import com.fasterxml.jackson.annotation.JsonInclude;

/** What the frontend receives: {status, reason?}. reasonCode is extra and ignored by the current UI. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EligibilityDto(String status, String reason, String reasonCode) {
    public static EligibilityDto from(EligibilityOutcome o) {
        return new EligibilityDto(o.status().name(), o.reason(), o.reasonCode());
    }
}
