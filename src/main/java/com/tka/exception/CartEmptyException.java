package com.tka.exception;

/** Thrown when an operation needs products in the cart but the cart is empty. */
public class CartEmptyException extends AmzException {

    private static final long serialVersionUID = 1L;

    public CartEmptyException(String message) {
        super(message);
    }
}
