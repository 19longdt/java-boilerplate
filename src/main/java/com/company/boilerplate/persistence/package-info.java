/**
 * PERSISTENCE IMPLEMENTATION — all framework-specific data access code lives here.
 *
 * <p>JPA entities and ES documents MUST NOT leave this package (ArchUnit R3). The service layer
 * MUST NOT import anything from this package (ArchUnit R2).
 *
 * <p>Sub-packages: relational (MSSQL + PostgreSQL, multi-datasource), search (Elasticsearch
 * read-only).
 */
package com.company.boilerplate.persistence;
