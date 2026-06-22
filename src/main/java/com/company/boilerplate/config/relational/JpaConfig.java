package com.company.boilerplate.config.relational;

import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * JPA configuration — enables repository scanning and entity scanning in separate scopes.
 *
 * <p>Placed in a {@code @Configuration} class (not on {@code @SpringBootApplication}) so that slice
 * tests such as {@code @WebMvcTest} do not load JPA infrastructure unnecessarily.
 */
@Configuration
@EntityScan("com.company.boilerplate.infrastructure.relational")
@EnableJpaRepositories("com.company.boilerplate.infrastructure.relational")
public class JpaConfig {}
