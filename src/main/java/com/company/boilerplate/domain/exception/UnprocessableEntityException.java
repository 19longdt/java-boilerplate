package com.company.boilerplate.domain.exception;

/**
 * Thrown when input is structurally valid but violates a business rule.
 *
 * <p>Maps to HTTP 422 Unprocessable Entity at {@code GlobalExceptionHandler}.
 */
public class UnprocessableEntityException extends BaseException {

    /**
     * Creates a new unprocessable-entity exception.
     *
     * @param errorCode stable contract identifier
     * @param message human-readable detail
     */
    public UnprocessableEntityException(String errorCode, String message) {
        super(errorCode, message);
    }

    /**
     * Creates a new unprocessable-entity exception from a typed error code.
     *
     * @param errorCode typed error code
     * @param args message arguments for i18n formatting
     */
    public UnprocessableEntityException(ErrorCode errorCode, Object... args) {
        super(errorCode, args);
    }
}
