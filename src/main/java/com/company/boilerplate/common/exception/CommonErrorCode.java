package com.company.boilerplate.common.exception;

import com.company.boilerplate.domain.exception.ErrorCode;

/** Common validation and cross-domain error codes. */
public enum CommonErrorCode implements ErrorCode {
    INVALID_COMPANY("INVALID_COMPANY", "error.common.invalid_company");

    private final String code;
    private final String messageKey;

    CommonErrorCode(String code, String messageKey) {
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
