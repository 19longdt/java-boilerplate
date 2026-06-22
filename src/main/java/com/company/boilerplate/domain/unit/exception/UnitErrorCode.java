package com.company.boilerplate.domain.unit.exception;

import com.company.boilerplate.domain.exception.ErrorCode;

/** Product-unit-specific error codes. */
public enum UnitErrorCode implements ErrorCode {
    NOT_FOUND("PRODUCT_UNIT_NOT_FOUND", "error.unit.not_found"),
    INVALID_NAME("INVALID_UNIT_NAME", "error.unit.invalid_name"),
    NAME_DUPLICATE("UNIT_NAME_DUPLICATE", "error.unit.name_duplicate"),
    INVALID_LIST("INVALID_PRODUCT_UNITS", "error.unit.invalid_list"),
    INVALID_PRIMARY("INVALID_PRIMARY_UNIT", "error.unit.invalid_primary"),
    PRODUCT_ID_MISMATCH("PRODUCT_ID_MISMATCH", "error.unit.product_id_mismatch"),
    INVALID_CONVERT_RATE("INVALID_CONVERT_RATE", "error.unit.invalid_convert_rate"),
    COMPANY_MISMATCH("UNIT_COMPANY_MISMATCH", "error.unit.company_mismatch"),
    PRODUCT_COMPANY_MISMATCH("PRODUCT_COMPANY_MISMATCH", "error.unit.product_company_mismatch");

    private final String code;
    private final String messageKey;

    UnitErrorCode(String code, String messageKey) {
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
