package com.dbu.noncafe.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns every failure into the same safe ApiError shape. Internal details (stack traces, SQL, class names)
 * are logged with an errorId but never sent to the client.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiError> handleApi(ApiException ex, HttpServletRequest req) {
        ResponseEntity.BodyBuilder b = ResponseEntity.status(ex.getCode().status());
        if (ex.getRetryAfterSeconds() != null) {
            b.header("Retry-After", String.valueOf(ex.getRetryAfterSeconds()));
        }
        return b.body(ApiError.of(ex.getCode(), ex.getMessage(), req.getRequestURI(), ex.getRetryAfterSeconds()));
    }

    @ExceptionHandler(RegistrarUnavailableException.class)
    ResponseEntity<ApiError> handleRegistrar(RegistrarUnavailableException ex, HttpServletRequest req) {
        log.error("Registrar unavailable: {}", ex.getMessage());
        return build(ErrorCode.REGISTRAR_UNAVAILABLE, req.getRequestURI());
    }

    @ExceptionHandler(EmailDeliveryException.class)
    ResponseEntity<ApiError> handleEmail(EmailDeliveryException ex, HttpServletRequest req) {
        log.error("Email delivery failed: {}", ex.getMessage());
        return build(ErrorCode.EMAIL_SERVICE_UNAVAILABLE, req.getRequestURI());
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiError> handleDenied(AccessDeniedException ex, HttpServletRequest req) {
        return build(ErrorCode.FORBIDDEN, req.getRequestURI());
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ResponseEntity<ApiError> handleConstraint(ConstraintViolationException ex, HttpServletRequest req) {
        return build(ErrorCode.VALIDATION_ERROR, req.getRequestURI());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> handleUnexpected(Exception ex, HttpServletRequest req) {
        String errorId = UUID.randomUUID().toString();
        log.error("Unexpected error errorId={}", errorId, ex);
        ApiError body = new ApiError(Instant.now(), 500, ErrorCode.INTERNAL_ERROR.name(),
                ErrorCode.INTERNAL_ERROR.defaultMessage(), req.getRequestURI(), null, errorId, null);
        return ResponseEntity.status(500).body(body);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<ApiError.FieldIssue> issues = ex.getBindingResult().getFieldErrors().stream()
                .map(f -> new ApiError.FieldIssue(f.getField(), "invalid value"))
                .toList();
        ApiError body = new ApiError(Instant.now(), 422, ErrorCode.VALIDATION_ERROR.name(),
                ErrorCode.VALIDATION_ERROR.defaultMessage(), path(request), issues, null, null);
        return ResponseEntity.unprocessableEntity().body(body);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ApiError body = new ApiError(Instant.now(), 400, ErrorCode.BAD_REQUEST.name(),
                ErrorCode.BAD_REQUEST.defaultMessage(), path(request), null, null, null);
        return ResponseEntity.badRequest().body(body);
    }

    /** Any other standard MVC error (405, 415, 404...) gets the same shape. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode statusCode, WebRequest request) {
        if (ex instanceof org.springframework.web.multipart.MaxUploadSizeExceededException) {
            ApiError tooBig = new ApiError(Instant.now(), 422, ErrorCode.FILE_REJECTED.name(),
                    ErrorCode.FILE_REJECTED.defaultMessage(), path(request), null, null, null);
            return ResponseEntity.unprocessableEntity().body(tooBig);
        }
        ApiError error = new ApiError(Instant.now(), statusCode.value(), "HTTP_" + statusCode.value(),
                "The request could not be processed.", path(request), null, null, null);
        return ResponseEntity.status(statusCode).headers(headers).body(error);
    }

    private static ResponseEntity<ApiError> build(ErrorCode code, String path) {
        return ResponseEntity.status(code.status()).body(ApiError.of(code, code.defaultMessage(), path));
    }

    private static String path(WebRequest request) {
        return request instanceof ServletWebRequest swr ? swr.getRequest().getRequestURI() : null;
    }
}
