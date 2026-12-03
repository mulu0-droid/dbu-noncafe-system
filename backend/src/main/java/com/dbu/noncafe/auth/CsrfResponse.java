package com.dbu.noncafe.auth;

public record CsrfResponse(String headerName, String token) {}
