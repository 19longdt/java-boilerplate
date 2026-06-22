package com.company.boilerplate.presentation.web.unit.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import io.swagger.v3.oas.annotations.media.Schema;

/** REST response for one product-unit link row. */
@Schema(description = "Product-unit relationship response payload")
public record ProductProductUnitResponse(
        int id,
        @Schema(description = "Company identifier") int comId,
        int productId,
        int productUnitId,
        String unitName,
        @Schema(description = "Whether this is the primary unit") Boolean isPrimary,
        @Schema(description = "Conversion rate against the primary unit") BigDecimal convertRate,
        @Schema(description = "Whether formula-based conversion is enabled") Boolean formula,
        @Schema(description = "Purchase price for this unit") BigDecimal purchasePrice,
        @Schema(description = "Selling price for this unit") BigDecimal salePrice,
        @Schema(description = "Whether direct sale is allowed on this unit") Boolean directSale,
        String description,
        @Schema(description = "On-hand quantity") BigDecimal onHand,
        String unitNormalizedName,
        @Schema(description = "Barcode for this product-unit row") String barCode,
        String productName,
        String normalizedName,
        Integer creator,
        Integer updater,
        LocalDateTime createTime,
        LocalDateTime updateTime) {}
