package com.electronics.backend.exception;

public class InvalidVerificationTokenException
        extends RuntimeException {

    public InvalidVerificationTokenException(String message) {
        super(message);
    }
}