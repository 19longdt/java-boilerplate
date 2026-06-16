/**
 * JPA entities — internal persistence model, never exposed outside {@code persistence/}.
 *
 * <p>Phase 1: one set of entities shared by MSSQL and PostgreSQL. Hibernate Dialect and Liquibase
 * handle DB-specific SQL syntax differences. Service never sees these classes.
 */
package com.company.boilerplate.persistence.relational.entity;
