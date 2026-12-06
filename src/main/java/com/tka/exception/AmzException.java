package com.tka.exception;

/**
 * Base class of every business exception in the AMZ application.
 * Extends RuntimeException so service methods stay free of throws clauses.
 */
public class AmzException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public AmzException(String message) {
        super(message);
    }
}
