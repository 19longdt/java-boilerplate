package com.company.boilerplate.presentation.web.unit.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/** REST request to replace one product-unit link row. */
@Schema(description = "Request to save one product-unit relationship row")
public record ProductProductUnitRequest(
        @Schema(description = "Company identifier") @NotNull(message = "{validation.not_null}") Integer comId,
        @NotNull(message = "{validation.not_null}") Integer productId,
        @NotNull(message = "{validation.not_null}") Integer productUnitId,
        @Size(max = 255, message = "{validation.size.max}") String unitName,
        @Schema(description = "Whether this is the primary unit") @NotNull(message = "{validation.not_null}")
                Boolean isPrimary,
        @Schema(description = "Conversion rate against the primary unit")
                @NotNull(message = "{validation.not_null}")
                @DecimalMin(value = "0.000001", message = "{validation.decimal_min}")
                BigDecimal convertRate,
        @Schema(description = "Whether formula-based conversion is enabled") Boolean formula,
        @Schema(description = "Purchase price for this unit") BigDecimal purchasePrice,
        @Schema(description = "Selling price for this unit") BigDecimal salePrice,
        @Schema(description = "Whether direct sale is allowed on this unit") Boolean directSale,
        @Size(max = 100, message = "{validation.size.max}") String description,
        @Schema(description = "On-hand quantity") BigDecimal onHand,
        @Size(max = 512, message = "{validation.size.max}") String unitNormalizedName,
        @Schema(description = "Barcode for this product-unit row") @Size(max = 50, message = "{validation.size.max}")
                String barCode,
        @Size(max = 512, message = "{validation.size.max}") String productName,
        @Size(max = 800, message = "{validation.size.max}") String normalizedName,
        Integer creator,
        Integer updater) {}
