package com.company.boilerplate.domain.exception;

/**
 * Thrown when input fails format or structural validation before reaching domain logic.
 *
 * <p>Maps to HTTP 400 Bad Request at {@code GlobalExceptionHandler}.
 */
public class BadRequestException extends BaseException {

    /**
     * Creates a new bad-request exception.
     *
     * @param errorCode stable contract identifier
     * @param message human-readable detail
     */
    public BadRequestException(String errorCode, String message) {
        super(errorCode, message);
    }

    /**
     * Creates a new bad-request exception from a typed error code.
     *
     * @param errorCode typed error code
     * @param args message arguments for i18n formatting
     */
    public BadRequestException(ErrorCode errorCode, Object... args) {
        super(errorCode, args);
    }
}
