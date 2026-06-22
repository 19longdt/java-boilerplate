package com.company.boilerplate.infrastructure.tenant;

import org.springframework.stereotype.Component;

import com.company.boilerplate.application.port.tenant.TenantResolver;

/** Infrastructure adapter that exposes {@link TenantContext} as the {@link TenantResolver} port. */
@Component
public class TenantResolverAdapter implements TenantResolver {

    @Override
    public String current() {
        return TenantContext.get();
    }
}
