package com.dbu.noncafe.otp;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

@Component
public class OtpGenerator {
    private final SecureRandom random = new SecureRandom(); // cryptographically secure, not java.util.Random

    public String generate(int length) {
        int bound = (int) Math.pow(10, length);
        return String.format("%0" + length + "d", random.nextInt(bound));
    }
}
