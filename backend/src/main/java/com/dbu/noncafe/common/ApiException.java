package com.dbu.noncafe.common;

public class ApiException extends RuntimeException {
    private final ErrorCode code;
    private final Integer retryAfterSeconds; // only for RATE_LIMITED

    public ApiException(ErrorCode code) {
        this(code, code.defaultMessage(), null);
    }

    public ApiException(ErrorCode code, String message) {
        this(code, message, null);
    }

    public ApiException(ErrorCode code, String message, Integer retryAfterSeconds) {
        super(message);
        this.code = code;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public ErrorCode getCode() { return code; }

    public Integer getRetryAfterSeconds() { return retryAfterSeconds; }
}
