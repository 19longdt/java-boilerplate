package com.company.boilerplate.common.exception;

import com.company.boilerplate.domain.exception.ErrorCode;

/** System and infrastructure error codes. */
public enum SystemErrorCode implements ErrorCode {
    ES_SEARCH_FAILED("ES_SEARCH_FAILED", "error.system.es_search_failed"),
    INTERNAL("INTERNAL", "error.system.internal");

    private final String code;
    private final String messageKey;

    SystemErrorCode(String code, String messageKey) {
        this.code = code;
        this.messageKey = messageKey;
    }

    @Override
    public String code() {
        return code;
    }

    @Override
    public String messageKey() {
        return messageKey;
    }
}
