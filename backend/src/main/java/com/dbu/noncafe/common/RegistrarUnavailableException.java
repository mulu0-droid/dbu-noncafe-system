package com.dbu.noncafe.common;

public class RegistrarUnavailableException extends RuntimeException {
    public RegistrarUnavailableException(String message) { super(message); }

    public RegistrarUnavailableException(String message, Throwable cause) { super(message, cause); }
}
