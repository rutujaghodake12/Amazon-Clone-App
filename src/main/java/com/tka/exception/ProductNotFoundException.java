package com.tka.exception;

/** Thrown when the requested product does not exist. */
public class ProductNotFoundException extends AmzException {

    private static final long serialVersionUID = 1L;

    public ProductNotFoundException(String message) {
        super(message);
    }
}
