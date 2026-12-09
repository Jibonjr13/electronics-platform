package com.electronics.backend.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class SecondFactorRequiredException extends ResponseStatusException {
    public SecondFactorRequiredException(String message) {
        super(HttpStatus.PRECONDITION_REQUIRED, message);
    }
}
