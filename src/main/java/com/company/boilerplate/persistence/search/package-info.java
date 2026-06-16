/**
 * Elasticsearch read-only search persistence.
 *
 * <p>CDC pipeline (external) is responsible for indexing SQL data into Elasticsearch. This service
 * MUST NOT write to ES (ArchUnit R7, ADR-0004). All methods are read/search only.
 */
package com.company.boilerplate.persistence.search;
