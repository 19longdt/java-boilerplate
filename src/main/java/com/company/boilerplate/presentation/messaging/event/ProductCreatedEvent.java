package com.company.boilerplate.presentation.messaging.event;

import java.math.BigDecimal;

/** Kafka event emitted when a product is created. */
public record ProductCreatedEvent(
        int id,
        int comId,
        String code,
        String name,
        String unit,
        BigDecimal inPrice,
        BigDecimal outPrice,
        String barCode,
        String barCode2,
        BigDecimal vatRate,
        String description,
        Boolean active,
        Integer creator,
        String image,
        Boolean inventoryTracking) {}
