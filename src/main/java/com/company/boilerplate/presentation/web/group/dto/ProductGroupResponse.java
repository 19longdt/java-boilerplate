package com.company.boilerplate.presentation.web.group.dto;

import java.time.LocalDateTime;

import io.swagger.v3.oas.annotations.media.Schema;

/** REST response for one product group. */
@Schema(description = "Product group response payload")
public record ProductGroupResponse(
        int id,
        @Schema(description = "Company identifier") int comId,
        String name,
        String code,
        String description,
        Integer creator,
        Integer updater,
        LocalDateTime createTime,
        LocalDateTime updateTime,
        String normalizedName,
        @Schema(description = "Parent group identifier", nullable = true) Long parentId) {}
