package com.company.boilerplate.domain.catalog.command;

import java.math.BigDecimal;

/** Command to update a product. */
public record UpdateProductCommand(
        int id,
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
        Integer updater,
        String image,
        Boolean inventoryTracking) {}
