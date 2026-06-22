package com.company.boilerplate.presentation.web.catalog.dto;

import jakarta.validation.constraints.NotNull;

import io.swagger.v3.oas.annotations.media.Schema;

/** REST request to update product active state. */
@Schema(description = "Request to update product active state")
public record ProductUpdateActiveRequest(@NotNull(message = "{validation.not_null}") Boolean active) {}
