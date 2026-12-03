package com.dbu.noncafe.crypto;

import static org.junit.jupiter.api.Assertions.*;

import com.dbu.noncafe.support.TestProps;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class FieldCipherTest {
    private final FieldCipher cipher = new FieldCipher(TestProps.props());

    @Test
    void roundTrip_andCiphertextHidesThePlaintext() {
        String enc = cipher.encryptString("1000123456789", "reg-1");
        assertFalse(enc.contains("1000123456789"));
        assertEquals("1000123456789", cipher.decryptString(enc, "reg-1"));
    }

    @Test
    void sameValueEncryptsDifferentlyEachTime() {
        assertNotEquals(cipher.encryptString("x", "a"), cipher.encryptString("x", "a")); // random IV
    }

    @Test
    void dataCannotBeMovedToAnotherRecord() {
        String enc = cipher.encryptString("secret", "record-A");
        assertThrows(IllegalStateException.class, () -> cipher.decryptString(enc, "record-B")); // AAD mismatch
    }

    @Test
    void tamperedCiphertextIsRejected() {
        byte[] enc = cipher.encrypt("secret".getBytes(StandardCharsets.UTF_8), "r");
        enc[enc.length - 1] ^= 1;
        assertThrows(IllegalStateException.class, () -> cipher.decrypt(enc, "r"));
    }

    @Test
    void badKeyIsRefusedAtStartup() {
        var p = TestProps.props();
        var bad = new com.dbu.noncafe.config.AppProperties(p.registrar(), p.email(), p.otp(), p.security(), p.cafe(),
                p.finance(), p.uploads(), new com.dbu.noncafe.config.AppProperties.Crypto("c2hvcnQ="), p.reports(), p.redis());
        assertThrows(IllegalStateException.class, () -> new FieldCipher(bad));
    }
}
