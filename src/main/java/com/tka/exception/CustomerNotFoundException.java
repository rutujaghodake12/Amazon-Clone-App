package com.tka.exception;

/** Thrown when the requested customer does not exist. */
public class CustomerNotFoundException extends AmzException {

    private static final long serialVersionUID = 1L;

    public CustomerNotFoundException(String message) {
        super(message);
    }
}
