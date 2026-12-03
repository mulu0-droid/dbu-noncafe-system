package com.dbu.noncafe.crypto;

import com.dbu.noncafe.config.AppProperties;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

/**
 * AES-256-GCM for phone numbers, bank account numbers and uploaded documents. Output = random 12-byte IV + ciphertext+tag.
 * The "aad" (the record's own id) is bound into the tag, so encrypted data cannot be moved to another record unnoticed.
 */
@Component
public class FieldCipher {
    private static final int IV_BYTES = 12;
    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public FieldCipher(AppProperties props) {
        byte[] k;
        try {
            k = Base64.getDecoder().decode(props.crypto().dataKey().trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("DATA_ENCRYPTION_KEY must be base64 (openssl rand -base64 32)");
        }
        if (k.length != 32) {
            throw new IllegalStateException("DATA_ENCRYPTION_KEY must decode to exactly 32 bytes");
        }
        this.key = new SecretKeySpec(k, "AES");
    }

    public byte[] encrypt(byte[] plain, String aad) {
        try {
            byte[] iv = new byte[IV_BYTES];
            random.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
            c.updateAAD(aad.getBytes(StandardCharsets.UTF_8));
            byte[] ct = c.doFinal(plain);
            byte[] out = new byte[IV_BYTES + ct.length];
            System.arraycopy(iv, 0, out, 0, IV_BYTES);
            System.arraycopy(ct, 0, out, IV_BYTES, ct.length);
            return out;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Encryption failed", e);
        }
    }

    public byte[] decrypt(byte[] data, String aad) {
        try {
            if (data.length <= IV_BYTES) {
                throw new IllegalStateException("Ciphertext too short");
            }
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, Arrays.copyOfRange(data, 0, IV_BYTES)));
            c.updateAAD(aad.getBytes(StandardCharsets.UTF_8));
            return c.doFinal(data, IV_BYTES, data.length - IV_BYTES);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Decryption failed (wrong key or tampered data)", e);
        }
    }

    public String encryptString(String plain, String aad) {
        return Base64.getEncoder().encodeToString(encrypt(plain.getBytes(StandardCharsets.UTF_8), aad));
    }

    public String decryptString(String token, String aad) {
        return new String(decrypt(Base64.getDecoder().decode(token), aad), StandardCharsets.UTF_8);
    }
}
