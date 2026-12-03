package com.dbu.noncafe.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;

/** The one error format used by every endpoint. `code` is what the frontend switches on. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(Instant timestamp, int status, String code, String message, String path,
                       List<FieldIssue> fieldErrors, String errorId, Integer retryAfterSeconds) {

    public record FieldIssue(String field, String message) {}

    public static ApiError of(ErrorCode code, String message, String path) {
        return new ApiError(Instant.now(), code.status().value(), code.name(), message, path, null, null, null);
    }

    public static ApiError of(ErrorCode code, String message, String path, Integer retryAfterSeconds) {
        return new ApiError(Instant.now(), code.status().value(), code.name(), message, path, null, null, retryAfterSeconds);
    }
}
