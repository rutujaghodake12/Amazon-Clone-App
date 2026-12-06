package com.tka.exception;

/** Thrown when login credentials are invalid. */
public class InvalidLoginException extends AmzException {

    private static final long serialVersionUID = 1L;

    public InvalidLoginException(String message) {
        super(message);
    }
}
