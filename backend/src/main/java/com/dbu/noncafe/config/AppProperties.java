package com.dbu.noncafe.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/** All application settings. Secrets come from environment variables, never from source code. */
@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @Valid @DefaultValue Registrar registrar,
        @Valid @DefaultValue Email email,
        @Valid @DefaultValue Otp otp,
        @Valid @DefaultValue Security security,
        @Valid @DefaultValue Cafe cafe,
        @Valid @DefaultValue Finance finance,
        @Valid @DefaultValue Uploads uploads,
        @Valid @DefaultValue Crypto crypto,
        @Valid @DefaultValue Reports reports,
        @Valid @DefaultValue Redis redis) {

    public enum CafeMode { MOCK, DISABLED }

    /** The Registrar is always reached over HTTP(S): the demo Mock Registrar and ICT's real API look the same to us. */
    public record Registrar(
            String baseUrl,
            String apiKey,
            @DefaultValue("false") boolean allowInsecureHttp, // plain http only for a private Docker network in demos
            @DefaultValue("3s") Duration connectTimeout,
            @DefaultValue("5s") Duration readTimeout) {}

    public record Email(
            @DefaultValue("no-reply@example.edu") String from,
            List<String> allowedDomains) {}

    public record Otp(
            @DefaultValue("6") @Min(4) @Max(9) int length,
            @DefaultValue("5m") Duration ttl,
            @DefaultValue("5") @Min(1) int maxAttempts,
            @DefaultValue("60s") Duration resendCooldown,
            @DefaultValue("5s") Duration resendGrace,          // tolerance so a Resend clicked at the end of the on-screen countdown is not refused
            @DefaultValue("5") @Min(1) int maxPerHour,
            @DefaultValue("10") @Min(1) int verifyAttemptsPerWindow, // per ID per 10 minutes, known or unknown ID alike
            @DefaultValue("false") boolean detailedErrors,           // false = expired/used/locked all look like OTP_INVALID
            @NotBlank @Size(min = 32, message = "OTP_HMAC_SECRET must be at least 32 characters") String hmacSecret) {}

    public record Security(
            @DefaultValue("http://localhost:5173") List<String> allowedOrigins,
            @DefaultValue("20") @Min(1) int authRequestsPerMinutePerIp) {}

    /** MOCK = demo adapter. DISABLED = jobs are queued but nothing is sent (no real Cafe API is confirmed yet). */
    public record Cafe(
            @DefaultValue("DISABLED") CafeMode mode,
            @DefaultValue("6") @Min(1) int maxAttempts) {}

    /** UNCONFIRMED: whether Finance staff get system access at all. Off until DBU decides. */
    public record Finance(@DefaultValue("false") boolean accessEnabled) {}

    public record Uploads(
            @DefaultValue("./uploads-data") String dir,
            @DefaultValue("5242880") @Min(1) long maxFileBytes, // 5 MB: same as the frontend's placeholder rule, unconfirmed
            @DefaultValue("3") @Min(1) int maxFiles) {}

    /** AES-256 key for phone, bank account and stored documents. base64 of 32 random bytes (openssl rand -base64 32). */
    public record Crypto(@NotBlank String dataKey) {}

    /** Columns of the Finance report. Finance's real format is UNCONFIRMED, so the list is configuration. */
    public record Reports(@DefaultValue("reference,studentId,fullName,department,faculty,network,phone,bankAccount") List<String> columns) {}

    public record Redis(@DefaultValue("false") boolean enabled) {}
}
