package com.dbu.mockregistrar;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record LookupRequest(@NotBlank @Pattern(regexp = "^[A-Za-z0-9/]{1,30}$") String studentId) {}
