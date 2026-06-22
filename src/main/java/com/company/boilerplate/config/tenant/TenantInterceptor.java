package com.company.boilerplate.config.tenant;

import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.lang.Nullable;
import org.springframework.web.servlet.HandlerInterceptor;

import com.company.boilerplate.infrastructure.tenant.TenantContext;

/**
 * Reads {@code X-Tenant-Id} from every inbound HTTP request and sets {@link TenantContext} for the
 * duration of the request.
 *
 * <p>MUST call {@link TenantContext#clear()} in {@link #afterCompletion} to prevent ThreadLocal
 * leaks across pooled threads (ADR-0201).
 */
public class TenantInterceptor implements HandlerInterceptor {

    private static final Logger LOG = LoggerFactory.getLogger(TenantInterceptor.class);
    private static final String TENANT_HEADER = "X-Tenant-Id";
    private static final String DEFAULT_TENANT = "mssql";
    private static final String MDC_KEY = "tenant";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String tenant = Optional.ofNullable(request.getHeader(TENANT_HEADER)).orElse(DEFAULT_TENANT);
        TenantContext.set(tenant);
        MDC.put(MDC_KEY, tenant);
        LOG.info("Tenant set: {} (from header={} )", tenant, request.getHeader(TENANT_HEADER) != null);
        return true;
    }

    @Override
    @SuppressWarnings("checkstyle:ParameterNumber") // HandlerInterceptor contract - signature fixed by Spring
    public void afterCompletion(
            HttpServletRequest request, HttpServletResponse response, Object handler, @Nullable Exception ex) {
        TenantContext.clear();
        MDC.remove(MDC_KEY);
    }
}
