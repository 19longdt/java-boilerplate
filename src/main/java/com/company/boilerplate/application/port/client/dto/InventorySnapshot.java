package com.company.boilerplate.application.port.client.dto;

import java.math.BigDecimal;

/** Current inventory snapshot returned by the external inventory service. */
public record InventorySnapshot(int inventoryId, BigDecimal currentCount, BigDecimal reservedCount) {

    /** Safe fallback used when the circuit is open — callers treat as data temporarily unavailable. */
    public static InventorySnapshot unavailable(int inventoryId) {
        return new InventorySnapshot(inventoryId, BigDecimal.ZERO, BigDecimal.ZERO);
    }
}
