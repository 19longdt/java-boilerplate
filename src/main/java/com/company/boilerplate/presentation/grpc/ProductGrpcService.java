package com.company.boilerplate.presentation.grpc;

import org.springframework.stereotype.Component;

import com.company.boilerplate.application.catalog.ProductCatalogService;
import com.company.boilerplate.presentation.grpc.mapper.ProductGrpcMapper;
import com.company.boilerplate.presentation.grpc.stub.ProductProto;

/** gRPC adapter for product catalog operations. */
@Component
public class ProductGrpcService {

    private final ProductCatalogService productCatalogService;
    private final ProductGrpcMapper mapper;

    /**
     * Creates the gRPC service with required dependencies.
     *
     * @param productCatalogService catalog service
     * @param mapper grpc mapper
     */
    public ProductGrpcService(ProductCatalogService productCatalogService, ProductGrpcMapper mapper) {
        this.productCatalogService = productCatalogService;
        this.mapper = mapper;
    }

    /**
     * Creates a product via gRPC.
     *
     * @param request proto request
     * @return proto response
     */
    public ProductProto.ProductResponse createProduct(ProductProto.CreateProductRequest request) {
        return mapper.toProtoResponse(productCatalogService.createProduct(mapper.toCreateCommand(request)));
    }

    /**
     * Returns a product by id via gRPC.
     *
     * @param request proto request
     * @return proto response
     */
    public ProductProto.ProductResponse getProductById(ProductProto.GetProductRequest request) {
        return mapper.toProtoResponse(productCatalogService.getById(request.productId()));
    }

    /**
     * Updates a product via gRPC.
     *
     * @param request proto request
     * @return proto response
     */
    public ProductProto.ProductResponse updateProduct(ProductProto.UpdateProductRequest request) {
        return mapper.toProtoResponse(productCatalogService.updateProduct(mapper.toUpdateCommand(request)));
    }

    /**
     * Updates product active state via gRPC.
     *
     * @param request proto request
     * @return empty response
     */
    public ProductProto.Empty updateActive(ProductProto.UpdateActiveRequest request) {
        productCatalogService.updateActive(request.productId(), request.active());
        return new ProductProto.Empty();
    }
}
