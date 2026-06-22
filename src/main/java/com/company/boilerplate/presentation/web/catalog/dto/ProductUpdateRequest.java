package com.company.boilerplate.presentation.web.catalog.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/** REST request to update a product. */
// CPD-OFF: intentionally mirrors ProductCreateRequest — differs only in updater vs creator field
@Schema(description = "Request to update mutable product fields")
public record ProductUpdateRequest(
        @Schema(description = "Company identifier") @NotNull(message = "{validation.not_null}") Integer comId,
        @NotBlank(message = "{validation.not_blank}") @Size(max = 50, message = "{validation.size.max}") String code,
        @NotBlank(message = "{validation.not_blank}") @Size(max = 500, message = "{validation.size.max}") String name,
        @Size(max = 255, message = "{validation.size.max}") String unit,
        @Schema(description = "Purchase price (>= 0)") @DecimalMin(value = "0", message = "{validation.decimal_min}")
                BigDecimal inPrice,
        @Schema(description = "Selling price (>= 0)") @DecimalMin(value = "0", message = "{validation.decimal_min}")
                BigDecimal outPrice,
        @Schema(description = "Primary barcode") @Size(max = 50, message = "{validation.size.max}") String barCode,
        @Schema(description = "Secondary barcode") @Size(max = 50, message = "{validation.size.max}") String barCode2,
        @Schema(description = "VAT rate (%)") BigDecimal vatRate,
        String description,
        Boolean active,
        Integer updater,
        @Size(max = 500, message = "{validation.size.max}") String image,
        @Schema(description = "Whether inventory tracking is enabled") Boolean inventoryTracking) {}
