package com.dbu.noncafe.auth;

import com.dbu.noncafe.common.StudentIds;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Field name `universityId` is what the frontend sends. */
public record StartAuthRequest(@NotBlank @Pattern(regexp = StudentIds.PATTERN) String universityId) {}
