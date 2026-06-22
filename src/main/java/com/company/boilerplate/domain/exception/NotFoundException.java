package com.company.boilerplate.domain.exception;

/**
 * Thrown when a requested resource does not exist.
 *
 * <p>Maps to HTTP 404 Not Found at {@code GlobalExceptionHandler}.
 */
public class NotFoundException extends BaseException {

    /**
     * Creates a new not-found exception.
     *
     * @param errorCode stable contract identifier
     * @param message human-readable detail
     */
    public NotFoundException(String errorCode, String message) {
        super(errorCode, message);
    }

    /**
     * Creates a new not-found exception from a typed error code.
     *
     * @param errorCode typed error code
     * @param args message arguments for i18n formatting
     */
    public NotFoundException(ErrorCode errorCode, Object... args) {
        super(errorCode, args);
    }
}
