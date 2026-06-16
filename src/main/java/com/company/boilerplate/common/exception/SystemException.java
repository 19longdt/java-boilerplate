package com.company.boilerplate.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Infrastructure or system-level failure — always maps to HTTP 500.
 *
 * <p>Use for: database unavailable, external service failure (after circuit breaker opens), MQ
 * publish failure, unexpected configuration error. The {@code errorCode} is for internal logging
 * only — do not expose details to API consumers.
 *
 * <p>Always include the root {@code cause} so the full stack trace is preserved in logs.
 */
public class SystemException extends BaseException {

  /**
   * Creates a system exception with the default internal-server-error status and root cause.
   *
   * @param errorCode internal error code for diagnostics
   * @param message human-readable system failure message
   * @param cause root cause preserved for logging and tracing
   */
  public SystemException(String errorCode, String message, Throwable cause) {
    super(errorCode, message, HttpStatus.INTERNAL_SERVER_ERROR, cause);
  }

  /**
   * Creates a system exception with the default internal-server-error status.
   *
   * @param errorCode internal error code for diagnostics
   * @param message human-readable system failure message
   */
  public SystemException(String errorCode, String message) {
    super(errorCode, message, HttpStatus.INTERNAL_SERVER_ERROR);
  }
}
