package com.tka.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

/**
 * Converts exceptions that reach the controller layer into a friendly error page.
 * (Form-level problems are normally caught inside the controllers and shown as
 * success / error messages on the same page.)
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler({ ProductNotFoundException.class,
            CustomerNotFoundException.class,
            OrderNotFoundException.class })
    public ModelAndView handleNotFound(AmzException ex) {
        log.warn("Resource not found: {}", ex.getMessage());
        return build(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    @ExceptionHandler({ AmzException.class, IllegalArgumentException.class })
    public ModelAndView handleBusiness(RuntimeException ex) {
        log.warn("Business rule violated: {} - {}", ex.getClass().getSimpleName(), ex.getMessage());
        return build(HttpStatus.BAD_REQUEST, "Request could not be completed", ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ModelAndView handleAny(Exception ex) {

        // 404 for unknown URLs, 405 for wrong HTTP method ... keep their real status
        if (ex instanceof ErrorResponse errorResponse) {
            HttpStatus status = HttpStatus.resolve(errorResponse.getStatusCode().value());
            if (status == null) {
                status = HttpStatus.INTERNAL_SERVER_ERROR;
            }
            log.warn("Request error {}: {}", status.value(), ex.getMessage());
            return build(status, status.getReasonPhrase(),
                    "The page or action you asked for is not available.");
        }

        log.error("Unexpected error", ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong",
                "An unexpected error occurred. Please try again later.");
    }

    // NOTE: the view is called "error-page" because the name "error" is
    // reserved by Spring Boot's own white-label error view.
    private ModelAndView build(HttpStatus status, String title, String message) {
        ModelAndView mav = new ModelAndView("error-page");
        mav.setStatus(status);
        mav.addObject("status", status.value());
        mav.addObject("title", title);
        mav.addObject("message", message);
        return mav;
    }
}
