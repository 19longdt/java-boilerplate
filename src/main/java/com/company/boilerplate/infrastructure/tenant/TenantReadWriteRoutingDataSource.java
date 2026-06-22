package com.company.boilerplate.infrastructure.tenant;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Routes DB connections to one of four HikariCP pools based on tenant × readOnly flag.
 *
 * <p>Routing keys: {@code mssql-primary}, {@code mssql-secondary}, {@code postgresql-primary},
 * {@code postgresql-secondary} — populated in {@link
 * com.company.boilerplate.config.relational.DataSourceConfig}. Unknown keys throw {@link
 * IllegalStateException} (lenient fallback disabled).
 *
 * <p>Read-only transactions ({@code @Transactional(readOnly=true)}) are routed to secondary pools
 * to reduce load on primary (ADR-0201).
 */
public class TenantReadWriteRoutingDataSource extends AbstractRoutingDataSource {

    private static final Logger LOG = LoggerFactory.getLogger(TenantReadWriteRoutingDataSource.class);

    @Override
    public Object determineCurrentLookupKey() {
        String tenant = Optional.ofNullable(TenantContext.get()).orElse("mssql");
        boolean readOnly = TransactionSynchronizationManager.isCurrentTransactionReadOnly();
        String key = tenant + (readOnly ? "-secondary" : "-primary");
        LOG.info("Routing → {} (tenant={}, readOnly={})", key, tenant, readOnly);
        return key;
    }
}
