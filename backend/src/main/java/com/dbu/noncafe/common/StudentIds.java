package com.dbu.noncafe.common;

import java.util.Locale;

public final class StudentIds {
    /**
     * Same rule as the frontend (src/pages/student/Identify.tsx): letters, digits and "/", up to 30.
     * UNCONFIRMED: the real DBU ID format must come from ICT. Keep this equal to the frontend until then.
     */
    public static final String PATTERN = "^[A-Za-z0-9/]{1,30}$";

    private StudentIds() {}

    /** Trim + upper-case so "demo0001" and "DEMO0001" are one student. Confirm IDs are case-insensitive. */
    public static String normalize(String raw) {
        return raw == null ? null : raw.trim().toUpperCase(Locale.ROOT);
    }

    /** Only ever shown to the signed-in student about their own mailbox. */
    public static String maskEmail(String email) {
        int at = email == null ? -1 : email.indexOf('@');
        if (at < 1) {
            return null;
        }
        return email.charAt(0) + "***" + email.substring(at);
    }
}
