package com.company.boilerplate;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Entry point of the Java boilerplate service.
 *
 * <p>Clean Architecture: presentation → application → domain ← infrastructure. See
 * docs/ADR/0101-clean-architecture.md.
 *
 * <p>Elastic APM is self-attached at startup via ObservabilityConfig — no {@code -javaagent} flag
 * required on the JVM command line.
 */
@SpringBootApplication
@EnableCaching
@EnableAsync
public class JavaBoilerplateApplication {

    /**
     * Boots the Spring application.
     *
     * @param args JVM startup arguments passed to Spring Boot
     */
    public static void main(String[] args) {
        SpringApplication.run(JavaBoilerplateApplication.class, args);
    }
}
