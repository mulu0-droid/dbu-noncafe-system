package com.dbu.noncafe.auth;

import com.dbu.noncafe.common.StudentIds;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record VerifyOtpRequest(
        @NotBlank @Pattern(regexp = StudentIds.PATTERN) String universityId,
        @NotBlank @Pattern(regexp = "^[0-9]{4,9}$") String code) {}
