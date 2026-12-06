package com.tka.exception;

/** Thrown when a product quantity is zero, negative or otherwise invalid. */
public class InvalidQuantityException extends AmzException {

    private static final long serialVersionUID = 1L;

    public InvalidQuantityException(String message) {
        super(message);
    }
}
