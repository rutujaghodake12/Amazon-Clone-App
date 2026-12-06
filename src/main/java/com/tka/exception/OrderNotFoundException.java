package com.tka.exception;

/** Thrown when the requested order does not exist. */
public class OrderNotFoundException extends AmzException {

    private static final long serialVersionUID = 1L;

    public OrderNotFoundException(String message) {
        super(message);
    }
}
