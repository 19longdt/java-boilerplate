package com.company.boilerplate.presentation.web.catalog.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import io.swagger.v3.oas.annotations.media.Schema;

/** REST response for a single product. */
@Schema(description = "Product response payload")
public record ProductResponse(
        int id,
        @Schema(description = "Company identifier") int comId,
        String code,
        String name,
        String unit,
        @Schema(description = "Purchase price (>= 0)") BigDecimal inPrice,
        @Schema(description = "Selling price (>= 0)") BigDecimal outPrice,
        @Schema(description = "Primary barcode") String barCode,
        @Schema(description = "Secondary barcode") String barCode2,
        @Schema(description = "VAT rate (%)") BigDecimal vatRate,
        @Schema(description = "Inventory identifier", nullable = true) Integer inventoryId,
        @Schema(description = "Inventory quantity", nullable = true) BigDecimal inventoryCount,
        String description,
        Boolean active,
        Integer creator,
        Integer updater,
        LocalDateTime createTime,
        LocalDateTime updateTime,
        String image,
        @Schema(description = "Whether inventory tracking is enabled") Boolean inventoryTracking) {}
