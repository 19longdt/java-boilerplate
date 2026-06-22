package com.company.boilerplate.presentation.grpc.stub;

/** Hand-written placeholders for gRPC message types defined in product.proto. */
public final class ProductProto {

    private ProductProto() {}

    /** Placeholder for proto-generated {@code CreateProductRequest}. */
    public record CreateProductRequest(
            int comId,
            String code,
            String name,
            String unit,
            String inPrice,
            String outPrice,
            String barCode,
            String barCode2,
            String vatRate,
            String description,
            boolean active,
            int creator,
            String image,
            boolean inventoryTracking) {}

    /** Placeholder for proto-generated {@code GetProductRequest}. */
    public record GetProductRequest(int productId) {}

    /** Placeholder for proto-generated {@code UpdateProductRequest}. */
    public record UpdateProductRequest(
            int productId,
            int comId,
            String code,
            String name,
            String unit,
            String inPrice,
            String outPrice,
            String barCode,
            String barCode2,
            String vatRate,
            String description,
            boolean active,
            int updater,
            String image,
            boolean inventoryTracking) {}

    /** Placeholder for proto-generated {@code UpdateActiveRequest}. */
    public record UpdateActiveRequest(int productId, boolean active) {}

    /** Placeholder for proto-generated {@code Empty}. */
    public record Empty() {}

    /** Placeholder for proto-generated {@code ProductResponse}. */
    public record ProductResponse(
            int id,
            int comId,
            String code,
            String name,
            String unit,
            String inPrice,
            String outPrice,
            boolean active) {}
}
