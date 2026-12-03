package com.dbu.noncafe.support;

import com.dbu.noncafe.crypto.FieldCipher;
import com.dbu.noncafe.registration.*;
import com.dbu.noncafe.security.StaffPrincipal;
import java.time.Instant;
import java.util.UUID;

/** Builders for tests. All data is fictional. */
public final class Fixtures {
    private Fixtures() {}

    public static StaffPrincipal staff(String role) {
        return new StaffPrincipal(UUID.randomUUID(), "demo." + role.toLowerCase(), "Demo " + role, role, false);
    }

    public static Registration registration(FieldCipher cipher, RegistrationStatus status, Instant at) {
        Registration r = new Registration();
        r.id = UUID.randomUUID();
        r.reference = "NC-2026-" + String.format("%06d", Math.abs(r.id.hashCode()) % 1_000_000);
        r.studentId = "DEMO0001";
        r.periodId = UUID.randomUUID();
        r.studentName = "Selam Tadesse";
        r.department = "Computer Science";
        r.faculty = "Faculty of Computing";
        r.academicYear = 3;
        r.network = Network.ETHIO_TELECOM;
        r.phoneEnc = cipher.encryptString("0912345678", r.id.toString());
        r.bankAccountEnc = cipher.encryptString("1000123456789", r.id.toString());
        r.bankLast4 = "6789";
        r.bankVerification = BankVerification.FINANCE_REVIEW;
        r.status = status;
        r.cafeAccessStatus = status == RegistrationStatus.APPROVED ? CafeAccessStatus.UPDATE_PENDING : CafeAccessStatus.ALLOWED;
        r.termsVersion = 1;
        r.termsAcceptedAt = at;
        r.idempotencyKey = UUID.randomUUID().toString();
        r.submittedAt = at;
        r.updatedAt = at;
        return r;
    }
}
