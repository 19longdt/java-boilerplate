package com.company.boilerplate.presentation.web.unit.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/** REST request to create a product unit. */
@Schema(description = "Request to create a product unit")
public record ProductUnitCreateRequest(
        @Schema(description = "Company identifier") @NotNull(message = "{validation.not_null}") Integer comId,
        @NotBlank(message = "{validation.not_blank}") @Size(max = 255, message = "{validation.size.max}") String name,
        @Size(max = 512, message = "{validation.size.max}") String description,
        @Schema(description = "External ERP reference identifier") Integer ebId,
        Boolean active,
        Integer creator) {}
