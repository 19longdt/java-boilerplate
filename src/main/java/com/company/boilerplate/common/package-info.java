/**
 * Cross-cutting infrastructure — exception hierarchy, error responses, audit, idempotency, tenant
 * context, MapStruct mappers shared across channels, and utilities.
 *
 * <p>No business logic lives here. No direct dependency on {@code persistence} implementations.
 */
package com.company.boilerplate.common;
