package com.company.boilerplate.domain.catalog.query;

import jakarta.validation.constraints.NotNull;

/** Full-text search query for Elasticsearch-backed product search. */
public record ProductSearchQuery(@NotNull Integer comId, String keyword, Boolean active) {}
