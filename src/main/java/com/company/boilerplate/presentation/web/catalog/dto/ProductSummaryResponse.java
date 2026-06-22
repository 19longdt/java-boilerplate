package com.company.boilerplate.presentation.web.catalog.dto;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;

/** REST response for a product in a list or search result. */
@Schema(description = "Compact product response payload for list and search screens")
public record ProductSummaryResponse(
        int id,
        @Schema(description = "Company identifier") int comId,
        String code,
        String name,
        @Schema(description = "Purchase price (>= 0)") BigDecimal inPrice,
        @Schema(description = "Selling price (>= 0)") BigDecimal outPrice,
        Boolean active) {}
