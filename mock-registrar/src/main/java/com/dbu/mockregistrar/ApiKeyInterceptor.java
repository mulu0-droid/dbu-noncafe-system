package com.dbu.mockregistrar;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/** Every /api and /demo call must carry the shared key in X-Api-Key (compared in constant time). */
@Component
public class ApiKeyInterceptor implements HandlerInterceptor {
    private final byte[] expectedDigest;

    public ApiKeyInterceptor(@Value("${registrar.api-key}") String apiKey) {
        if (apiKey == null || apiKey.length() < 24) {
            throw new IllegalStateException("REGISTRAR_API_KEY must be set and at least 24 characters long");
        }
        this.expectedDigest = sha256(apiKey);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String supplied = request.getHeader("X-Api-Key");
        if (supplied != null && MessageDigest.isEqual(sha256(supplied), expectedDigest)) {
            return true;
        }
        response.setStatus(401);
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":\"unauthorized\"}");
        return false;
    }

    private static byte[] sha256(String s) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
