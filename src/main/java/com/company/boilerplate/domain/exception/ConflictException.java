package com.company.boilerplate.domain.exception;

/**
 * Thrown when an operation conflicts with existing state (duplicate, cycle, state clash).
 *
 * <p>Maps to HTTP 409 Conflict at {@code GlobalExceptionHandler}.
 */
public class ConflictException extends BaseException {

    /**
     * Creates a new conflict exception.
     *
     * @param errorCode stable contract identifier
     * @param message human-readable detail
     */
    public ConflictException(String errorCode, String message) {
        super(errorCode, message);
    }

    /**
     * Creates a new conflict exception from a typed error code.
     *
     * @param errorCode typed error code
     * @param args message arguments for i18n formatting
     */
    public ConflictException(ErrorCode errorCode, Object... args) {
        super(errorCode, args);
    }
}
