package com.company.boilerplate.presentation.messaging;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.company.boilerplate.application.catalog.ProductCatalogService;
import com.company.boilerplate.application.port.idempotency.IdempotencyStore;
import com.company.boilerplate.presentation.messaging.event.ProductCreatedEvent;
import com.company.boilerplate.presentation.messaging.mapper.ProductEventMapper;

/**
 * Kafka consumer for inbound product events.
 *
 * <p>Idempotency: each message is checked against {@link IdempotencyStore} before processing and
 * marked after success — guarantees at-most-once execution even with at-least-once Kafka delivery
 * (ADR-0301).
 *
 * <p>No {@code @Transactional} on this class — transactions are owned by the application service
 * layer (R9). Failed messages are retried by the configured {@code DefaultErrorHandler} and routed
 * to the dead-letter topic after exhausted retries.
 */
@Component
public class ProductConsumer {

    private final ProductCatalogService productCatalogService;
    private final IdempotencyStore idempotencyStore;
    private final ProductEventMapper mapper;

    /**
     * Creates the consumer with required dependencies.
     *
     * @param productCatalogService handles product catalog commands
     * @param idempotencyStore checks and records processed message ids
     * @param mapper maps inbound events to application commands
     */
    public ProductConsumer(
            ProductCatalogService productCatalogService, IdempotencyStore idempotencyStore, ProductEventMapper mapper) {
        this.productCatalogService = productCatalogService;
        this.idempotencyStore = idempotencyStore;
        this.mapper = mapper;
    }

    /**
     * Handles a {@link ProductCreatedEvent} — creates the product idempotently.
     *
     * @param event inbound product-created event
     */
    @KafkaListener(topics = "${app.kafka.topics.product-events}", groupId = "${spring.kafka.consumer.group-id}")
    public void onProductCreated(ProductCreatedEvent event) {
        String messageId = event.comId() + ":" + event.id();
        if (idempotencyStore.isProcessed(messageId)) {
            return;
        }
        productCatalogService.createProduct(mapper.toCreateCommand(event));
        idempotencyStore.markProcessed(messageId);
    }
}
