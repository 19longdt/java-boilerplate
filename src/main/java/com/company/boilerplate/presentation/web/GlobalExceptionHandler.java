package com.company.boilerplate.presentation.web;

import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.company.boilerplate.domain.exception.BadRequestException;
import com.company.boilerplate.domain.exception.BaseException;
import com.company.boilerplate.domain.exception.ConflictException;
import com.company.boilerplate.domain.exception.NotFoundException;
import com.company.boilerplate.domain.exception.SystemException;
import com.company.boilerplate.domain.exception.UnprocessableEntityException;
import com.company.boilerplate.presentation.web.dto.BaseResponse;

/**
 * Maps domain exceptions to the standard REST API response envelope.
 *
 * <p>This is the only class aware of the {@code HttpStatus} to exception-type mapping. Domain
 * exceptions carry no HTTP semantics; the mapping lives here (ADR-0101).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final MessageSource messageSource;

    /**
     * Creates the exception handler with i18n message support.
     *
     * @param messageSource message bundle source
     */
    public GlobalExceptionHandler(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    /**
     * Maps a not-found exception to HTTP 404.
     *
     * @param ex the not-found exception
     * @param locale request locale
     * @return 404 response with error code
     */
    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<BaseResponse<Void>> handleNotFound(NotFoundException ex, Locale locale) {
        return buildErrorResponse(HttpStatus.NOT_FOUND, ex.getErrorCode(), resolve(ex, locale));
    }

    /**
     * Maps a bad-request exception to HTTP 400.
     *
     * @param ex the bad-request exception
     * @param locale request locale
     * @return 400 response with error code
     */
    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<BaseResponse<Void>> handleBadRequest(BadRequestException ex, Locale locale) {
        return buildErrorResponse(HttpStatus.BAD_REQUEST, ex.getErrorCode(), resolve(ex, locale));
    }

    /**
     * Maps a conflict exception to HTTP 409.
     *
     * @param ex the conflict exception
     * @param locale request locale
     * @return 409 response with error code
     */
    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<BaseResponse<Void>> handleConflict(ConflictException ex, Locale locale) {
        return buildErrorResponse(HttpStatus.CONFLICT, ex.getErrorCode(), resolve(ex, locale));
    }

    /**
     * Maps an unprocessable-entity exception to HTTP 422.
     *
     * @param ex the unprocessable-entity exception
     * @param locale request locale
     * @return 422 response with error code
     */
    @ExceptionHandler(UnprocessableEntityException.class)
    public ResponseEntity<BaseResponse<Void>> handleUnprocessable(UnprocessableEntityException ex, Locale locale) {
        return buildErrorResponse(HttpStatus.UNPROCESSABLE_ENTITY, ex.getErrorCode(), resolve(ex, locale));
    }

    /**
     * Maps a system exception to HTTP 500 with a localized safe message.
     *
     * @param ex the system exception
     * @param locale request locale
     * @return 500 response with localized message
     */
    @ExceptionHandler(SystemException.class)
    public ResponseEntity<BaseResponse<Void>> handleSystem(SystemException ex, Locale locale) {
        return buildErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR, ex.getErrorCode(), resolve(ex, locale));
    }

    /**
     * Maps Jakarta Bean Validation failures to HTTP 400 with field-level messages in the data field.
     *
     * @param ex the validation exception from {@code @Valid} binding
     * @param locale request locale
     * @return 400 response with field-level errors
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<BaseResponse<List<String>>> handleValidation(
            MethodArgumentNotValidException ex, Locale locale) {
        return buildValidationResponse(ex, locale);
    }

    /**
     * Maps {@code @ModelAttribute} binding failures to HTTP 400 when {@code @Valid} is absent.
     *
     * @param ex the bind exception from model attribute binding
     * @param locale request locale
     * @return 400 response with field-level errors
     */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<BaseResponse<List<String>>> handleBind(BindException ex, Locale locale) {
        return buildValidationResponse(ex, locale);
    }

    /**
     * Catch-all for unexpected exceptions not covered by more specific handlers.
     *
     * <p>Logs the full stack trace and returns HTTP 500 in the standard envelope so the caller
     * always receives a machine-readable error body instead of Spring's default HTML/JSON error page.
     *
     * @param ex the unhandled exception
     * @param locale request locale
     * @return 500 response with INTERNAL error code
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<BaseResponse<Void>> handleUnexpected(Exception ex, Locale locale) {
        LOG.error("Unhandled exception", ex);
        String message = messageSource.getMessage("error.system.internal", null, "Internal server error", locale);
        return buildErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL", message);
    }

    private ResponseEntity<BaseResponse<List<String>>> buildValidationResponse(BindException ex, Locale locale) {
        List<String> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(this::toFieldErrorMessage)
                .toList();
        String message = messageSource.getMessage("error.validation", null, "Validation failed", locale);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new BaseResponse<>(false, "VALIDATION_ERROR", message, errors));
    }

    private ResponseEntity<BaseResponse<Void>> buildErrorResponse(HttpStatus status, String errorCode, String detail) {
        return ResponseEntity.status(status).body(BaseResponse.error(errorCode, detail));
    }

    private String resolve(BaseException ex, Locale locale) {
        if (ex.getMessageKey() != null) {
            return messageSource.getMessage(ex.getMessageKey(), ex.getMessageArgs(), ex.getMessage(), locale);
        }
        return ex.getMessage();
    }

    private String toFieldErrorMessage(FieldError fieldError) {
        return fieldError.getField() + ": " + fieldError.getDefaultMessage();
    }
}
