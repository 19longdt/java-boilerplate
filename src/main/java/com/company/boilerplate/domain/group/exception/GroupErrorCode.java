package com.company.boilerplate.domain.group.exception;

import com.company.boilerplate.domain.exception.ErrorCode;

/** Product-group-specific error codes. */
public enum GroupErrorCode implements ErrorCode {
    NOT_FOUND("GROUP_NOT_FOUND", "error.group.not_found"),
    CODE_DUPLICATE("GROUP_CODE_DUPLICATE", "error.group.code_duplicate"),
    PARENT_COMPANY_MISMATCH("GROUP_PARENT_COMPANY_MISMATCH", "error.group.parent_company_mismatch"),
    COMPANY_MISMATCH("GROUP_COMPANY_MISMATCH", "error.group.company_mismatch"),
    HAS_CHILDREN("GROUP_HAS_CHILDREN", "error.group.has_children"),
    HAS_PRODUCT_LINKS("GROUP_HAS_PRODUCT_LINKS", "error.group.has_product_links"),
    PRODUCT_LIST_DUPLICATE("PRODUCT_LIST_DUPLICATE", "error.group.product_list_duplicate"),
    PRODUCT_LIST_INVALID("PRODUCT_LIST_INVALID", "error.group.product_list_invalid"),
    PRODUCT_COMPANY_MISMATCH("PRODUCT_COMPANY_MISMATCH", "error.group.product_company_mismatch");

    private final String code;
    private final String messageKey;

    GroupErrorCode(String code, String messageKey) {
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
