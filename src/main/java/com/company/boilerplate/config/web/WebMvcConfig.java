package com.company.boilerplate.config.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.company.boilerplate.config.tenant.TenantInterceptor;

/**
 * Spring MVC configuration — registers cross-cutting HTTP interceptors.
 *
 * <p>{@link TenantInterceptor} is created inline (no Spring bean) so that {@code @WebMvcTest} slice
 * tests load this configurer without requiring the full application context.
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new TenantInterceptor());
    }
}
