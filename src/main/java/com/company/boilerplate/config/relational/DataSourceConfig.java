package com.company.boilerplate.config.relational;

import java.util.Map;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;

import com.zaxxer.hikari.HikariDataSource;

import com.company.boilerplate.infrastructure.tenant.TenantReadWriteRoutingDataSource;

/**
 * Configures four HikariCP datasource pools and wires them through {@link
 * TenantReadWriteRoutingDataSource} + {@link LazyConnectionDataSourceProxy}.
 *
 * <p>Routing: tenant (mssql|pg) × read-only flag → one of four pools (ADR-0201). {@link
 * LazyConnectionDataSourceProxy} defers physical connection acquisition until the first actual
 * statement — avoids holding connections for read-only transactions that never touch DB.
 */
@Configuration
public class DataSourceConfig {

    private static final Logger LOG = LoggerFactory.getLogger(DataSourceConfig.class);

    /**
     * MSSQL primary datasource (writes + non-read-only reads).
     *
     * @return configured HikariCP datasource
     */
    @Bean
    @ConfigurationProperties("app.datasource.mssql.primary")
    public HikariDataSource mssqlPrimaryDataSource() {
        return DataSourceBuilder.create().type(HikariDataSource.class).build();
    }

    /**
     * MSSQL secondary datasource (read-only transactions).
     *
     * @return configured HikariCP datasource
     */
    @Bean
    @ConfigurationProperties("app.datasource.mssql.secondary")
    public HikariDataSource mssqlSecondaryDataSource() {
        return DataSourceBuilder.create().type(HikariDataSource.class).build();
    }

    /**
     * PostgreSQL primary datasource.
     *
     * @return configured HikariCP datasource
     */
    @Bean
    @ConfigurationProperties("app.datasource.postgresql.primary")
    public HikariDataSource pgPrimaryDataSource() {
        return DataSourceBuilder.create().type(HikariDataSource.class).build();
    }

    /**
     * PostgreSQL secondary datasource (read-only transactions).
     *
     * @return configured HikariCP datasource
     */
    @Bean
    @ConfigurationProperties("app.datasource.postgresql.secondary")
    public HikariDataSource pgSecondaryDataSource() {
        return DataSourceBuilder.create().type(HikariDataSource.class).build();
    }

    /**
     * Routing datasource that selects the correct pool based on tenant × read-only flag.
     *
     * @param mssqlPrimary MSSQL primary pool
     * @param mssqlSecondary MSSQL secondary pool
     * @param pgPrimary PostgreSQL primary pool
     * @param pgSecondary PostgreSQL secondary pool
     * @return configured routing datasource
     */
    @Bean
    @SuppressWarnings("checkstyle:ParameterNumber") // 4 datasource pools required by multi-tenant routing config
    public TenantReadWriteRoutingDataSource routingDataSource(
            @Qualifier("mssqlPrimaryDataSource") HikariDataSource mssqlPrimary,
            @Qualifier("mssqlSecondaryDataSource") HikariDataSource mssqlSecondary,
            @Qualifier("pgPrimaryDataSource") HikariDataSource pgPrimary,
            @Qualifier("pgSecondaryDataSource") HikariDataSource pgSecondary) {
        TenantReadWriteRoutingDataSource routing = new TenantReadWriteRoutingDataSource();
        routing.setTargetDataSources(Map.of(
                "mssql-primary", mssqlPrimary,
                "mssql-secondary", mssqlSecondary,
                "postgresql-primary", pgPrimary,
                "postgresql-secondary", pgSecondary));
        routing.setDefaultTargetDataSource(mssqlPrimary);
        // Disable silent fallback — unknown tenant throws immediately instead of routing to MSSQL
        routing.setLenientFallback(false);
        routing.afterPropertiesSet();
        LOG.info("DataSource pools initialized:");
        LOG.info("  mssql-primary        [pool={}] {}", mssqlPrimary.getPoolName(), mssqlPrimary.getJdbcUrl());
        LOG.info("  mssql-secondary      [pool={}] {}", mssqlSecondary.getPoolName(), mssqlSecondary.getJdbcUrl());
        LOG.info("  postgresql-primary   [pool={}] {}", pgPrimary.getPoolName(), pgPrimary.getJdbcUrl());
        LOG.info("  postgresql-secondary [pool={}] {}", pgSecondary.getPoolName(), pgSecondary.getJdbcUrl());
        return routing;
    }

    /**
     * Primary datasource bean — wraps routing datasource with lazy connection proxy.
     *
     * <p>{@link LazyConnectionDataSourceProxy} defers physical connection acquisition until the first
     * statement, which avoids checkout from pool for transactions that are never actually used
     * (ADR-0201 mandate).
     *
     * @param routingDataSource the routing datasource
     * @return lazy-wrapped primary datasource
     */
    @Primary
    @Bean
    public DataSource dataSource(TenantReadWriteRoutingDataSource routingDataSource) {
        return new LazyConnectionDataSourceProxy(routingDataSource);
    }
}
