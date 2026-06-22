package com.company.boilerplate.domain.catalog.query;

import jakarta.validation.constraints.NotNull;

/** RDBMS filter query for back-office product lists. */
public record ProductFilterQuery(@NotNull Integer comId, Boolean active, String code) {}
