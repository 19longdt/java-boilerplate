package com.company.boilerplate.integration;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;

import com.company.boilerplate.application.port.client.ExternalInventoryPort;
import com.company.boilerplate.application.port.client.dto.InventoryQuery;
import com.company.boilerplate.application.port.client.dto.InventorySnapshot;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;

/**
 * Verifies that the Resilience4j circuit breaker opens after the configured failure threshold.
 *
 * <p>Uses an in-process WireMock server (ADR-0501: no Docker) to simulate the external inventory
 * service returning HTTP 500. After 10 failures the circuit breaker state must transition to {@link
 * CircuitBreaker.State#OPEN} and the fallback ({@link InventorySnapshot#unavailable(int)}) is
 * returned (ADR-0302).
 *
 * <p>This test always runs — WireMock is in-process and no external infra is needed.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@TestPropertySource(properties = "external.inventory.base-url=http://localhost:18082")
class CircuitBreakerIT {

    private static final int WIREMOCK_PORT = 18082;
    private static final int SLIDING_WINDOW_SIZE = 10;
    private static final int INVENTORY_ID = 1;

    private WireMockServer wireMockServer;

    @Autowired
    ExternalInventoryPort inventoryPort;

    @Autowired
    CircuitBreakerRegistry circuitBreakerRegistry;

    @BeforeEach
    void startWireMock() {
        wireMockServer =
                new WireMockServer(WireMockConfiguration.wireMockConfig().port(WIREMOCK_PORT));
        wireMockServer.start();
        wireMockServer.stubFor(
                get(urlPathMatching("/inventory/.*")).willReturn(aResponse().withStatus(500)));

        circuitBreakerRegistry.circuitBreaker("externalInventory").reset();
    }

    @AfterEach
    void stopWireMock() {
        if (wireMockServer != null && wireMockServer.isRunning()) {
            wireMockServer.stop();
        }
    }

    @Test
    void externalServiceFails_circuitOpens_fallbackReturnsUnavailable() {
        InventoryQuery query = new InventoryQuery(1, 1, INVENTORY_ID);

        IntStream.range(0, SLIDING_WINDOW_SIZE).forEach(i -> {
            CompletableFuture<InventorySnapshot> result = inventoryPort.getSnapshot(query);
            try {
                result.join();
            } catch (Exception ignored) {
                // fallback handles errors — join() may throw CompletionException wrapping fallback
            }
        });

        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("externalInventory");
        assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        // after circuit opens, fallback must return unavailable snapshot (not throw)
        InventorySnapshot fallback = inventoryPort.getSnapshot(query).join();
        assertThat(fallback).isEqualTo(InventorySnapshot.unavailable(INVENTORY_ID));
    }
}
