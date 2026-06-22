package com.company.boilerplate.domain.exception;

/** Marker interface for domain and infrastructure error-code enums. */
public interface ErrorCode {

    /**
     * Returns the stable error code sent to API clients.
     *
     * @return stable error code string
     */
    String code();

    /**
     * Returns the i18n message key resolved from the message bundle.
     *
     * @return message bundle key
     */
    String messageKey();
}
