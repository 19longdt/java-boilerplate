package com.company.boilerplate.domain.catalog.model;

import java.math.BigDecimal;

/** Summary result used for search and recommendation output. */
public record ProductSummaryResult(
        int id, int comId, String code, String name, BigDecimal inPrice, BigDecimal outPrice, Boolean active) {}
