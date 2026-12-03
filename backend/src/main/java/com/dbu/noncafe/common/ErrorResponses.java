package com.dbu.noncafe.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.MediaType;

/** Writes an ApiError from places that are outside Spring MVC (security filters). */
public final class ErrorResponses {
    private ErrorResponses() {}

    public static void write(HttpServletResponse res, ObjectMapper mapper, ErrorCode code, String path)
            throws IOException {
        write(res, mapper, code, path, null);
    }

    public static void write(HttpServletResponse res, ObjectMapper mapper, ErrorCode code, String path,
                             Integer retryAfterSeconds) throws IOException {
        res.setStatus(code.status().value());
        if (retryAfterSeconds != null) {
            res.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
        }
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        mapper.writeValue(res.getOutputStream(), ApiError.of(code, code.defaultMessage(), path, retryAfterSeconds));
    }
}
