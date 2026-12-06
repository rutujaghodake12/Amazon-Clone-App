package com.tka.exception;

/** Thrown when an order cannot be cancelled (for example it has already shipped). */
public class OrderCancellationException extends AmzException {

    private static final long serialVersionUID = 1L;

    public OrderCancellationException(String message) {
        super(message);
    }
}
