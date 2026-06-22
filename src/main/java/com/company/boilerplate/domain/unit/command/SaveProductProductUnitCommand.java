package com.company.boilerplate.domain.unit.command;

import java.math.BigDecimal;

/** Command to save one product-unit link row. */
public record SaveProductProductUnitCommand(
        int comId,
        int productId,
        int productUnitId,
        String unitName,
        Boolean isPrimary,
        BigDecimal convertRate,
        Boolean formula,
        BigDecimal purchasePrice,
        BigDecimal salePrice,
        Boolean directSale,
        String description,
        BigDecimal onHand,
        String unitNormalizedName,
        String barCode,
        String productName,
        String normalizedName,
        Integer creator,
        Integer updater) {}
