package com.company.boilerplate.application.port.tenant;

/** Port for resolving the current tenant identifier — decouples application from infrastructure routing. */
public interface TenantResolver {

    /**
     * Returns the current tenant identifier, or {@code null} if not set.
     *
     * @return tenant identifier (e.g. {@code "mssql"} or {@code "pg"})
     */
    String current();
}
