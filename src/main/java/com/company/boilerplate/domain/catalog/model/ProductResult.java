package com.company.boilerplate.domain.catalog.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Result that represents the core product aggregate view used by services. */
public record ProductResult(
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
        Integer inventoryId,
        BigDecimal inventoryCount,
        String description,
        Boolean active,
        Integer creator,
        Integer updater,
        LocalDateTime createTime,
        LocalDateTime updateTime,
        String image,
        Boolean inventoryTracking) {

    /** Returns a copy with {@code inventoryCount} replaced by a live value from the inventory service. */
    public ProductResult withInventoryCount(BigDecimal updatedCount) {
        return new ProductResult(
                id,
                comId,
                code,
                name,
                unit,
                inPrice,
                outPrice,
                barCode,
                barCode2,
                vatRate,
                inventoryId,
                updatedCount,
                description,
                active,
                creator,
                updater,
                createTime,
                updateTime,
                image,
                inventoryTracking);
    }
}
