package com.company.boilerplate.domain.exception;

/**
 * Root exception for all application-defined runtime errors.
 *
 * <p>Subclasses map to HTTP status codes at {@code GlobalExceptionHandler}; no HTTP dependency
 * here. Use {@code errorCode} (e.g. {@code "PRODUCT_NOT_FOUND"}) so clients can distinguish cases
 * within the same HTTP status without coupling to exception class names.
 *
 * <p>ArchUnit R14 enforces that every {@code *Exception} class in the codebase extends this class.
 */
public abstract class BaseException extends RuntimeException {

    private final String errorCode;
    private final String messageKey;
    private final Object[] messageArgs;

    protected BaseException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
        this.messageKey = null;
        this.messageArgs = null;
    }

    protected BaseException(String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.messageKey = null;
        this.messageArgs = null;
    }

    protected BaseException(ErrorCode errorCode, Object... args) {
        super(errorCode.messageKey());
        this.errorCode = errorCode.code();
        this.messageKey = errorCode.messageKey();
        this.messageArgs = args;
    }

    protected BaseException(ErrorCode errorCode, Throwable cause, Object... args) {
        super(errorCode.messageKey(), cause);
        this.errorCode = errorCode.code();
        this.messageKey = errorCode.messageKey();
        this.messageArgs = args;
    }

    /**
     * Returns the application-level error code (e.g. {@code "PRODUCT_NOT_FOUND"}).
     *
     * @return non-null error code string
     */
    public String getErrorCode() {
        return errorCode;
    }

    /**
     * Returns the message bundle key when this exception was created from an {@link ErrorCode}.
     *
     * @return message key or {@code null} for legacy constructors
     */
    public String getMessageKey() {
        return messageKey;
    }

    /**
     * Returns the message arguments used with the localized message template.
     *
     * @return message arguments or {@code null} for legacy constructors
     */
    public Object[] getMessageArgs() {
        return messageArgs;
    }
}
