package com.dbu.noncafe.common;

import org.springframework.http.HttpStatus;

/**
 * Stable, machine-readable error codes. Names match what the existing frontend already understands
 * (src/api/errors.ts and i18n "err.*" keys). The frontend never shows backend message text.
 */
public enum ErrorCode {
    BAD_REQUEST(HttpStatus.BAD_REQUEST, "The request could not be read."),
    VALIDATION_ERROR(HttpStatus.UNPROCESSABLE_ENTITY, "The request is invalid."),
    OTP_INVALID(HttpStatus.BAD_REQUEST, "The verification code is not valid."),
    OTP_EXPIRED(HttpStatus.BAD_REQUEST, "The verification code has expired."),
    OTP_USED(HttpStatus.BAD_REQUEST, "The verification code was already used."),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "Too many requests. Please try again later."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "Authentication is required."),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "The username or password is not correct."),
    PASSWORD_CHANGE_REQUIRED(HttpStatus.FORBIDDEN, "You must change your password before continuing."),
    PASSWORD_POLICY(HttpStatus.UNPROCESSABLE_ENTITY, "The new password does not meet the policy."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "The requested item was not found."),
    INVALID_STATE(HttpStatus.CONFLICT, "This action is not allowed in the current state."),
    CONFLICT(HttpStatus.CONFLICT, "The item was changed by someone else. Reload and try again."),
    FEATURE_DISABLED(HttpStatus.FORBIDDEN, "This feature is not enabled."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "You are not allowed to perform this action."),
    STUDENT_NOT_FOUND(HttpStatus.NOT_FOUND, "The student record was not found."),
    REGISTRAR_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "The student records service is temporarily unavailable."),
    EMAIL_SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "The verification email could not be sent."),
    // Declared now so the API contract is stable; used by later phases.
    PERIOD_CLOSED(HttpStatus.CONFLICT, "The registration period is closed."),
    STUDENT_INELIGIBLE(HttpStatus.FORBIDDEN, "The student is not eligible for non-cafe registration."),
    DUPLICATE(HttpStatus.CONFLICT, "An active application already exists."),
    TERMS_REQUIRED(HttpStatus.UNPROCESSABLE_ENTITY, "The terms must be accepted."),
    TERMS_OUTDATED(HttpStatus.CONFLICT, "A newer version of the terms is available."),
    NETWORK_INVALID(HttpStatus.UNPROCESSABLE_ENTITY, "The mobile network is not valid."),
    PHONE_INVALID(HttpStatus.UNPROCESSABLE_ENTITY, "The phone number is not valid."),
    BANK_INVALID(HttpStatus.UNPROCESSABLE_ENTITY, "The bank account number is not valid."),
    FILE_REJECTED(HttpStatus.UNPROCESSABLE_ENTITY, "A document was rejected."),
    CAFE_INTEGRATION_FAILED(HttpStatus.BAD_GATEWAY, "The cafeteria access system could not be updated."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred.");

    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(HttpStatus status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus status() { return status; }

    public String defaultMessage() { return defaultMessage; }
}
