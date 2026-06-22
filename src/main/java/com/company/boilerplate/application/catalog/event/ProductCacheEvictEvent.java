package com.company.boilerplate.application.catalog.event;

/**
 * Signals that a product's cached representation must be invalidated after the enclosing
 * transaction commits (ADR-0401).
 *
 * <p>Published by mutating application service methods; consumed by {@code
 * ProductCacheEvictListener} with {@code AFTER_COMMIT} phase to avoid evicting a valid entry on
 * rollback.
 */
public record ProductCacheEvictEvent(int comId, int productId) {}
