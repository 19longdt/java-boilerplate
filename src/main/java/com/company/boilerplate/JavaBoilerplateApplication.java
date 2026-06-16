package com.company.boilerplate;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Entry point of the Java boilerplate service.
 *
 * <p>Layered architecture: Input → Service → Repository. See docs/ARCHITECTURE.md and
 * docs/ADR/0001-kien-truc-layered-ranh-gioi-linh-hoat.md for architectural decisions.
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
