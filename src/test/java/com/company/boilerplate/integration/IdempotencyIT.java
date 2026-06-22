package com.company.boilerplate.integration;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;

import com.company.boilerplate.application.catalog.ProductCatalogService;
import com.company.boilerplate.application.port.idempotency.IdempotencyStore;
import com.company.boilerplate.presentation.messaging.ProductConsumer;
import com.company.boilerplate.presentation.messaging.event.ProductCreatedEvent;

/** Verifies that the Kafka consumer processes duplicate messages exactly once. */
class IdempotencyIT extends BaseIT {

    @Autowired
    ProductConsumer productConsumer;

    @MockBean
    IdempotencyStore idempotencyStore;

    @MockBean
    ProductCatalogService productCatalogService;

    @Test
    void duplicateMessage_processedOnlyOnce() {
        ProductCreatedEvent event = new ProductCreatedEvent(
                42,
                1,
                "P001",
                "Widget",
                "BOX",
                BigDecimal.ONE,
                BigDecimal.TEN,
                "BC1",
                "BC2",
                BigDecimal.ONE,
                "desc",
                true,
                7,
                "img",
                true);
        String messageId = event.comId() + ":" + event.id();

        when(idempotencyStore.isProcessed(messageId)).thenReturn(false).thenReturn(true);

        productConsumer.onProductCreated(event);
        productConsumer.onProductCreated(event);

        verify(productCatalogService, times(1)).createProduct(any());
    }
}
