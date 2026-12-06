package com.tka.exception;

/** Thrown when a payment cannot be processed (invalid details, already paid, ...). */
public class PaymentFailedException extends AmzException {

    private static final long serialVersionUID = 1L;

    public PaymentFailedException(String message) {
        super(message);
    }
}
