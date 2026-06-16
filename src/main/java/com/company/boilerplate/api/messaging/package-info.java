/**
 * Message queue inbound adapters (Kafka consumers) and outbound publishers.
 *
 * <p>All consumers MUST be idempotent — see common/idempotency and ADR-0005. Consumer class names
 * end with {@code Consumer} (ArchUnit R8).
 */
package com.company.boilerplate.api.messaging;
