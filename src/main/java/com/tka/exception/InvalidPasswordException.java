package com.tka.exception;

/** Thrown when password validation fails (old password, policy or confirmation). */
public class InvalidPasswordException extends AmzException {

    private static final long serialVersionUID = 1L;

    public InvalidPasswordException(String message) {
        super(message);
    }
}
