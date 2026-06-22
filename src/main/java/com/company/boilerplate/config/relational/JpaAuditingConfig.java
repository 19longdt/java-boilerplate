package com.company.boilerplate.config.relational;

import java.util.Optional;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Enables JPA Auditing so that {@code @CreatedBy}, {@code @LastModifiedBy}, {@code @CreatedDate},
 * and {@code @LastModifiedDate} fields on entities are populated automatically.
 *
 * <p>The auditor is resolved from the JWT {@code sub} claim via {@link SecurityContextHolder}. When
 * no authentication is present (e.g. background tasks) the optional is empty and the field is left
 * unchanged.
 */
@Configuration
@EnableJpaAuditing(auditorAwareRef = "currentUserAuditor")
public class JpaAuditingConfig {

    /**
     * Provides the current user name from the Spring Security context for JPA auditing.
     *
     * @return auditor-aware bean reading the JWT subject claim
     */
    @Bean
    public AuditorAware<String> currentUserAuditor() {
        return () -> Optional.ofNullable(SecurityContextHolder.getContext().getAuthentication())
                .map(Authentication::getName);
    }
}
