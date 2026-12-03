package com.dbu.noncafe.otp;

import com.dbu.noncafe.config.AppProperties;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

/**
 * HMAC-SHA256 with a server-side secret. A stolen database alone cannot reveal or brute-force codes,
 * because the secret is not stored there. The studentId and challengeId are mixed in so a hash cannot be reused.
 */
@Component
public class OtpHasher {
    private final SecretKeySpec key;

    public OtpHasher(AppProperties props) {
        this.key = new SecretKeySpec(props.otp().hmacSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    public String hash(String studentId, UUID challengeId, String code) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256"); // Mac is not thread-safe, so one per call
            mac.init(key);
            byte[] out = mac.doFinal((studentId + ":" + challengeId + ":" + code).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(out);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC unavailable", e);
        }
    }
}
