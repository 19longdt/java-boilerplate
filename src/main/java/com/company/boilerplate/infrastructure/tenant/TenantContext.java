package com.company.boilerplate.infrastructure.tenant;

/**
 * ThreadLocal holder for the current tenant identifier.
 *
 * <p>Must be cleared in filter/interceptor {@code afterCompletion} to prevent leaks across pooled
 * threads (ADR-0201).
 */
public final class TenantContext {

    private static final ThreadLocal<String> TENANT = new ThreadLocal<>();

    private TenantContext() {}

    /**
     * Sets the current tenant.
     *
     * @param tenant tenant identifier (e.g. "mssql" or "pg")
     */
    public static void set(String tenant) {
        TENANT.set(tenant);
    }

    /**
     * Returns the current tenant, or {@code null} if not set.
     *
     * @return tenant identifier
     */
    public static String get() {
        return TENANT.get();
    }

    /** Clears the current tenant from ThreadLocal — MUST be called in afterCompletion. */
    public static void clear() {
        TENANT.remove();
    }
}
