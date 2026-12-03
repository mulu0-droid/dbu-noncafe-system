package com.dbu.noncafe.registration;

import static org.junit.jupiter.api.Assertions.*;

import com.dbu.noncafe.common.ApiException;
import com.dbu.noncafe.common.ErrorCode;
import org.junit.jupiter.api.Test;

/** These formats are the frontend's own rules (src/validation.ts), unconfirmed by DBU. */
class RegistrationRulesTest {
    private static ErrorCode codeOf(Runnable r) {
        return assertThrows(ApiException.class, r::run).getCode();
    }

    @Test
    void network() {
        assertEquals(Network.SAFARICOM, RegistrationRules.network("SAFARICOM"));
        assertEquals(ErrorCode.NETWORK_INVALID, codeOf(() -> RegistrationRules.network("OTHER")));
        assertEquals(ErrorCode.NETWORK_INVALID, codeOf(() -> RegistrationRules.network(null)));
    }

    @Test
    void phoneMustMatchTheChosenNetwork() {
        assertEquals("0912345678", RegistrationRules.phone(Network.ETHIO_TELECOM, "0912345678"));
        assertEquals("0712345678", RegistrationRules.phone(Network.SAFARICOM, "0712345678"));
        assertEquals(ErrorCode.PHONE_INVALID, codeOf(() -> RegistrationRules.phone(Network.SAFARICOM, "0912345678")));
        assertEquals(ErrorCode.PHONE_INVALID, codeOf(() -> RegistrationRules.phone(Network.ETHIO_TELECOM, "091234567")));
    }

    @Test
    void bankAccount() {
        assertEquals("1000123456789", RegistrationRules.bank("1000123456789"));
        assertEquals(ErrorCode.BANK_INVALID, codeOf(() -> RegistrationRules.bank("2000123456789")));
        assertEquals(ErrorCode.BANK_INVALID, codeOf(() -> RegistrationRules.bank("1000 12345678")));
    }

    @Test
    void masking() {
        assertEquals("09******78", RegistrationRules.maskPhone("0912345678"));
        assertEquals("*********6789", RegistrationRules.maskBank("6789"));
    }
}
