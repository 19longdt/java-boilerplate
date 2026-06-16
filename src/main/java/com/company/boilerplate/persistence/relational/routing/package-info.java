/**
 * Multi-datasource routing — tenant × read/write axis.
 *
 * <p>Routing key = {@code TenantContext.get() + (readOnly ? "-secondary" : "-primary")} producing
 * four keys: mssql-primary, mssql-secondary, pg-primary, pg-secondary.
 *
 * <p>{@code LazyConnectionDataSourceProxy} MUST wrap {@code AbstractRoutingDataSource} — without
 * it, the connection is acquired before Spring sets the {@code readOnly} flag, causing {@code
 * isCurrentTransactionReadOnly()} to always return {@code false} (ADR-0002).
 */
package com.company.boilerplate.persistence.relational.routing;
