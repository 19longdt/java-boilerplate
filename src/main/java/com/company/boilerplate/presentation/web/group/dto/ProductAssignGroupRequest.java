package com.company.boilerplate.presentation.web.group.dto;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import io.swagger.v3.oas.annotations.media.Schema;

/** REST request to assign products to a group. */
@Schema(description = "Request to assign multiple products into one group")
public record ProductAssignGroupRequest(
        @Schema(description = "Company identifier") @NotNull(message = "{validation.not_null}") Integer comId,
        @Schema(description = "Product group identifier") @NotNull(message = "{validation.not_null}") Integer groupId,
        @Schema(description = "Product identifiers to assign") @NotEmpty(message = "{validation.not_empty}")
                List<Integer> productIds,
        @Schema(description = "User who performs the operation") @Positive(message = "{validation.positive}")
                int creator) {}
