package com.dbu.noncafe.eligibility;

import com.dbu.noncafe.integration.registrar.RegistrarStudent;

/** Internal result (carries the Registrar record and period). The API only exposes status + reason. */
public record EligibilityOutcome(Status status, String reasonCode, String reason,
                                 RegistrarStudent student, RegistrationPeriod period) {

    /** Names match the frontend's EligibilityStatus. */
    public enum Status { ELIGIBLE, NOT_ELIGIBLE, PERIOD_CLOSED, UNAVAILABLE, EXISTING_APPLICATION }

    static EligibilityOutcome of(Status s) { return new EligibilityOutcome(s, null, null, null, null); }

    static EligibilityOutcome notEligible(String code, String reason, RegistrarStudent student) {
        return new EligibilityOutcome(Status.NOT_ELIGIBLE, code, reason, student, null);
    }
}
