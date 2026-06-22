package com.company.boilerplate.domain.catalog.command;

import java.math.BigDecimal;

/** Command to create a product. */
public record CreateProductCommand(
        int comId,
        String code,
        String name,
        String unit,
        BigDecimal inPrice,
        BigDecimal outPrice,
        String barCode,
        String barCode2,
        BigDecimal vatRate,
        String description,
        Boolean active,
        Integer creator,
        String image,
        Boolean inventoryTracking) {}
