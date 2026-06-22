package com.company.boilerplate.presentation.web.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/** Generic paginated REST response wrapper. */
@Schema(description = "Paginated response payload")
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {}
