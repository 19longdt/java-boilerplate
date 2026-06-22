package com.company.boilerplate.domain.unit.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Result representing one product-unit link. */
public record ProductProductUnitResult(
        int id,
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
        Integer updater,
        LocalDateTime createTime,
        LocalDateTime updateTime) {}
