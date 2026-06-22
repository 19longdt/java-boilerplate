package com.company.boilerplate.domain.exception;

/**
 * Thrown for unexpected infrastructure or system failures.
 *
 * <p>Maps to HTTP 500 Internal Server Error at {@code GlobalExceptionHandler}. Root cause is always
 * logged but never exposed to the API response.
 */
public class SystemException extends BaseException {

    /**
     * Creates a new system exception.
     *
     * @param errorCode stable contract identifier
     * @param message human-readable detail
     */
    public SystemException(String errorCode, String message) {
        super(errorCode, message);
    }

    /**
     * Creates a new system exception from a typed error code.
     *
     * @param errorCode typed error code
     * @param args message arguments for i18n formatting
     */
    public SystemException(ErrorCode errorCode, Object... args) {
        super(errorCode, args);
    }

    /**
     * Creates a new system exception with a root cause.
     *
     * @param errorCode stable contract identifier
     * @param message human-readable detail
     * @param cause underlying infrastructure exception
     */
    public SystemException(String errorCode, String message, Throwable cause) {
        super(errorCode, message, cause);
    }

    /**
     * Creates a new system exception with a root cause from a typed error code.
     *
     * @param errorCode typed error code
     * @param cause underlying infrastructure exception
     * @param args message arguments for i18n formatting
     */
    public SystemException(ErrorCode errorCode, Throwable cause, Object... args) {
        super(errorCode, cause, args);
    }
}
