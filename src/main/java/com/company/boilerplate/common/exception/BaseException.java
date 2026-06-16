package com.company.boilerplate.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Root exception for all application-defined exceptions.
 *
 * <p>Two subtypes are provided: {@link BusinessException} for domain/validation errors (4xx) and
 * {@link SystemException} for infrastructure failures (5xx).
 *
 * <p>ArchUnit R14 enforces that every class whose name ends with {@code Exception} extends this
 * class — preventing raw {@code RuntimeException} throws throughout the codebase.
 */
public abstract class BaseException extends RuntimeException {

  private final String errorCode;
  private final HttpStatus httpStatus;

  protected BaseException(String errorCode, String message, HttpStatus httpStatus) {
    super(message);
    this.errorCode = errorCode;
    this.httpStatus = httpStatus;
  }

  protected BaseException(
      String errorCode, String message, HttpStatus httpStatus, Throwable cause) {
    super(message, cause);
    this.errorCode = errorCode;
    this.httpStatus = httpStatus;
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
   * Returns the HTTP status to be used when mapping this exception to an HTTP response.
   *
   * @return HTTP status code
   */
  public HttpStatus getHttpStatus() {
    return httpStatus;
  }
}
