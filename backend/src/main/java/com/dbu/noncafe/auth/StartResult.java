package com.dbu.noncafe.auth;

/**
 * Answer to /auth/start and /auth/resend-otp. Same shape AND same content for every student ID: it carries
 * no masked email and no hint whether the ID exists, was throttled, or whether an email was sent.
 */
public record StartResult(long expiresInSeconds, long resendAfterSeconds) {}
