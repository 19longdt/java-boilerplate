package com.company.boilerplate.presentation.web.unit.dto;

import java.time.LocalDateTime;

import io.swagger.v3.oas.annotations.media.Schema;

/** REST response for one product unit. */
@Schema(description = "Product unit response payload")
public record ProductUnitResponse(
        int id,
        @Schema(description = "Company identifier") int comId,
        String name,
        String description,
        @Schema(description = "External ERP reference identifier", nullable = true) Integer ebId,
        Boolean active,
        LocalDateTime createTime,
        Integer updater,
        LocalDateTime updateTime,
        Integer creator) {}
