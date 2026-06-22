package com.company.boilerplate.domain.catalog.exception;

import com.company.boilerplate.domain.exception.ErrorCode;

/** Product-specific error codes. */
public enum ProductErrorCode implements ErrorCode {
    NOT_FOUND("PRODUCT_NOT_FOUND", "error.product.not_found"),
    INVALID_CODE("INVALID_PRODUCT_CODE", "error.product.invalid_code"),
    INVALID_NAME("INVALID_PRODUCT_NAME", "error.product.invalid_name"),
    INVALID_IN_PRICE("INVALID_IN_PRICE", "error.product.invalid_in_price"),
    INVALID_OUT_PRICE("INVALID_OUT_PRICE", "error.product.invalid_out_price"),
    CODE_DUPLICATE("PRODUCT_CODE_DUPLICATE", "error.product.code_duplicate"),
    COMPANY_MISMATCH("PRODUCT_COMPANY_MISMATCH", "error.product.company_mismatch");

    private final String code;
    private final String messageKey;

    ProductErrorCode(String code, String messageKey) {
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
