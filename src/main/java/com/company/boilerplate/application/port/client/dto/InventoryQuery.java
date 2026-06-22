package com.company.boilerplate.application.port.client.dto;

/** Query to fetch the current inventory snapshot for a product from the external inventory service. */
public record InventoryQuery(int comId, int productId, int inventoryId) {}
