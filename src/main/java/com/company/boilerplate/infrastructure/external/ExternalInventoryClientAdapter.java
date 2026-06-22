package com.company.boilerplate.infrastructure.external;

import java.util.concurrent.CompletableFuture;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.company.boilerplate.application.port.client.ExternalInventoryPort;
import com.company.boilerplate.application.port.client.dto.InventoryQuery;
import com.company.boilerplate.application.port.client.dto.InventorySnapshot;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import io.github.resilience4j.timelimiter.annotation.TimeLimiter;

/**
 * Infrastructure adapter for the external inventory service.
 *
 * <p>Decorator order (outer → inner): {@link TimeLimiter} → {@link CircuitBreaker} → {@link Retry}.
 * Read enrichment fallback: returns {@link InventorySnapshot#unavailable(int)} so callers can
 * display partial product data when the circuit is open (ADR-0302).
 */
@Component
public class ExternalInventoryClientAdapter implements ExternalInventoryPort {

    private static final Logger LOG = LoggerFactory.getLogger(ExternalInventoryClientAdapter.class);

    private final RestClient restClient;

    /**
     * Constructs the adapter with a dedicated {@link RestClient} pointed at the inventory service.
     *
     * @param builder shared {@link RestClient.Builder} provided by Spring Boot auto-configuration
     * @param baseUrl base URL of the external inventory service (property: external.inventory.base-url)
     */
    public ExternalInventoryClientAdapter(
            RestClient.Builder builder, @Value("${external.inventory.base-url:http://localhost:8082}") String baseUrl) {
        this.restClient = builder.baseUrl(baseUrl).build();
    }

    @Override
    @CircuitBreaker(name = "externalInventory", fallbackMethod = "inventoryFallback")
    @Retry(name = "externalInventory")
    @TimeLimiter(name = "externalInventory")
    public CompletableFuture<InventorySnapshot> getSnapshot(InventoryQuery query) {
        return CompletableFuture.supplyAsync(() -> restClient
                .get()
                .uri("/inventory/{inventoryId}", query.inventoryId())
                .retrieve()
                .body(InventorySnapshot.class));
    }

    private CompletableFuture<InventorySnapshot> inventoryFallback(InventoryQuery query, Throwable ex) {
        LOG.warn("Circuit open for externalInventory (inventoryId={}): {}", query.inventoryId(), ex.getMessage());
        return CompletableFuture.completedFuture(InventorySnapshot.unavailable(query.inventoryId()));
    }
}
