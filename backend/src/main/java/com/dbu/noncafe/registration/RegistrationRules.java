package com.dbu.noncafe.registration;

import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.ErrorCode;
import java.util.regex.Pattern;

/**
 * Field formats. IDENTICAL to the existing frontend (src/validation.ts) and UNCONFIRMED by DBU: they stay exactly
 * as the frontend has them until DBU confirms the official formats. Keep this the single place to change them.
 */
public final class RegistrationRules {
    private RegistrationRules() {}

    private static final Pattern ETHIO_TELECOM = Pattern.compile("^09\\d{8}$");
    private static final Pattern SAFARICOM = Pattern.compile("^07\\d{8}$");
    private static final Pattern CBE_ACCOUNT = Pattern.compile("^1000\\d{9}$");

    public static Network network(String v) {
        try {
            return Network.valueOf(v == null ? "" : v.trim());
        } catch (IllegalArgumentException e) {
            throw new ApiException(ErrorCode.NETWORK_INVALID);
        }
    }

    public static String phone(Network n, String v) {
        String p = v == null ? "" : v.trim();
        Pattern rule = n == Network.ETHIO_TELECOM ? ETHIO_TELECOM : SAFARICOM;
        if (!rule.matcher(p).matches()) {
            throw new ApiException(ErrorCode.PHONE_INVALID);
        }
        return p;
    }

    public static String bank(String v) {
        String b = v == null ? "" : v.trim();
        if (!CBE_ACCOUNT.matcher(b).matches()) {
            throw new ApiException(ErrorCode.BANK_INVALID);
        }
        return b;
    }

    public static String maskPhone(String phone) {
        return phone.substring(0, 2) + "******" + phone.substring(phone.length() - 2);
    }

    public static String maskBank(String last4) {
        return "*********" + last4;
    }
}
