package com.company.boilerplate.application.port.client;

import java.util.concurrent.CompletableFuture;

import com.company.boilerplate.application.port.client.dto.InventoryQuery;
import com.company.boilerplate.application.port.client.dto.InventorySnapshot;

/**
 * Outbound port — fetches current inventory snapshot from the external inventory service.
 *
 * <p>Used for read enrichment when displaying product details that include live stock data.
 * {@code Product.inventoryId} is the key linking a product to its inventory record.
 */
public interface ExternalInventoryPort {

    /**
     * Returns the current inventory snapshot for a product.
     *
     * <p>Implementations must handle unavailability gracefully — callers may proceed with
     * {@link InventorySnapshot#unavailable(int)} when the circuit is open.
     *
     * @param query inventory query carrying comId, productId, and inventoryId
     * @return current inventory snapshot
     */
    CompletableFuture<InventorySnapshot> getSnapshot(InventoryQuery query);
}
