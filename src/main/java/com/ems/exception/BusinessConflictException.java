package com.ems.exception;

/**
 * Signals a valid request that conflicts with a business invariant.
 * REST controllers map this exception to HTTP 409 Conflict.
 */
public class BusinessConflictException extends RuntimeException {

    public BusinessConflictException(String message) {
        super(message);
    }
}
