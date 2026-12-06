package com.tka.exception;

/** Thrown when a product is unavailable or the requested quantity exceeds stock. */
public class ProductOutOfStockException extends AmzException {

    private static final long serialVersionUID = 1L;

    public ProductOutOfStockException(String message) {
        super(message);
    }
}
