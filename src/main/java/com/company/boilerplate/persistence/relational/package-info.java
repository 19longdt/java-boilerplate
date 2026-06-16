/**
 * Relational persistence — JPA entities, Spring Data repositories, and multi-datasource routing.
 *
 * <p>Phase 1 (current): single entity set shared by MSSQL and PostgreSQL, routed via {@code
 * AbstractRoutingDataSource} wrapped in {@code LazyConnectionDataSourceProxy}.
 *
 * <p>Phase 2 (when schemas diverge): split into mssql/ and postgresql/ sub-packages each with its
 * own {@code EntityManagerFactory}. Repository implementation becomes a tenant-aware delegator.
 * Service is unchanged in both phases (ADR-0002).
 */
package com.company.boilerplate.persistence.relational;
