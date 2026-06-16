package com.company.boilerplate.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Domain or validation error that the client can understand and act upon.
 *
 * <p>Use for: entity not found (404), invalid input (400), conflict (409), business rule violation
 * (422). The {@code errorCode} is safe to expose to API consumers.
 *
 * <p>Mapped to an HTTP response by {@code GlobalExceptionHandler} using {@link #getHttpStatus()}.
 */
public class BusinessException extends BaseException {

  /**
   * Creates a business exception with an explicit HTTP status.
   *
   * @param errorCode stable error code safe to expose to clients
   * @param message human-readable business error message
   * @param httpStatus HTTP status mapped to the client response
   */
  public BusinessException(String errorCode, String message, HttpStatus httpStatus) {
    super(errorCode, message, httpStatus);
  }

  /**
   * Creates a business exception with an explicit HTTP status and root cause.
   *
   * @param errorCode stable error code safe to expose to clients
   * @param message human-readable business error message
   * @param httpStatus HTTP status mapped to the client response
   * @param cause root cause preserved for diagnostics
   */
  public BusinessException(
      String errorCode, String message, HttpStatus httpStatus, Throwable cause) {
    super(errorCode, message, httpStatus, cause);
  }
}
