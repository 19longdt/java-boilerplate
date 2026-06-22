package com.company.boilerplate.integration;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;

/**
 * Base class for integration tests that need real database infrastructure.
 *
 * <p>Uses {@link SpringBootTest} with a random port so each test class gets an isolated HTTP
 * server. The H2 fallback in {@code application-test.yml} ensures the Spring context always starts
 * even without real databases — tests are then skipped via {@code assumeTrue} when {@code
 * MSSQL_PRIMARY_URL} is not configured in the environment (ADR-0501).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class BaseIT {

    @Autowired
    Environment environment;

    @BeforeAll
    void checkInfrastructure() {
        String mssqlUrl = System.getenv("MSSQL_PRIMARY_URL");
        assumeTrue(
                mssqlUrl != null && !mssqlUrl.isBlank(),
                "Skipping integration test — MSSQL_PRIMARY_URL env var not configured (ADR-0501)");
    }
}
