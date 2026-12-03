package com.dbu.noncafe.registration;

/** Shape of the frontend's SubmitResult. bankVerification starts as FINANCE_REVIEW: no automatic CBE check exists. */
public record SubmitResultDto(String reference, String bankVerification) {}
