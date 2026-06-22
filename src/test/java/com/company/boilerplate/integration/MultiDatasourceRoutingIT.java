package com.company.boilerplate.integration;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.company.boilerplate.infrastructure.tenant.TenantContext;
import com.company.boilerplate.infrastructure.tenant.TenantReadWriteRoutingDataSource;

/**
 * Verifies that {@link TenantReadWriteRoutingDataSource} selects the correct HikariCP pool based on
 * the current tenant and transaction read-only flag (ADR-0201).
 *
 * <p>Skips when {@code MSSQL_PRIMARY_URL} is not configured — see {@link BaseIT}.
 */
class MultiDatasourceRoutingIT extends BaseIT {

    @Autowired
    TenantReadWriteRoutingDataSource routingDataSource;

    @AfterEach
    void cleanup() {
        TenantContext.clear();
        TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
    }

    @Test
    void mssqlTenant_writePath_selectsPrimaryPool() {
        TenantContext.set("mssql");

        Object key = routingDataSource.determineCurrentLookupKey();

        assertThat(key).isEqualTo("mssql-primary");
    }

    @Test
    void mssqlTenant_readOnlyTransaction_selectsSecondaryPool() {
        TenantContext.set("mssql");
        TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);

        Object key = routingDataSource.determineCurrentLookupKey();

        assertThat(key).isEqualTo("mssql-secondary");
    }

    @Test
    void postgresqlTenant_writePath_selectsPgPrimaryPool() {
        TenantContext.set("postgresql");

        Object key = routingDataSource.determineCurrentLookupKey();

        assertThat(key).isEqualTo("pg-primary");
    }
}
