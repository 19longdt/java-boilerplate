package com.company.boilerplate.domain.catalog.model;

import java.math.BigDecimal;

/** Lightweight product projection for dropdowns and autocomplete. */
public record ProductLightResult(int id, String code, String name, BigDecimal inPrice, BigDecimal outPrice) {}
