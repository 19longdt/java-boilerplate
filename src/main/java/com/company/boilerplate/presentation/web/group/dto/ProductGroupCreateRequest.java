package com.company.boilerplate.presentation.web.group.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/** REST request to create a product group. */
@Schema(description = "Request to create a product group")
public record ProductGroupCreateRequest(
        @Schema(description = "Company identifier") @NotNull(message = "{validation.not_null}") Integer comId,
        @NotBlank(message = "{validation.not_blank}") @Size(max = 512, message = "{validation.size.max}") String name,
        @NotBlank(message = "{validation.not_blank}") @Size(max = 512, message = "{validation.size.max}") String code,
        @Size(max = 512, message = "{validation.size.max}") String description,
        @Schema(description = "Parent group identifier", nullable = true) Long parentId,
        @Schema(description = "User who creates the group") Integer creator) {}
