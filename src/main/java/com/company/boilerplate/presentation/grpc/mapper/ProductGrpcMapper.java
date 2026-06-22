package com.company.boilerplate.presentation.grpc.mapper;

import java.math.BigDecimal;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.company.boilerplate.domain.catalog.command.CreateProductCommand;
import com.company.boilerplate.domain.catalog.command.UpdateProductCommand;
import com.company.boilerplate.domain.catalog.model.ProductResult;
import com.company.boilerplate.presentation.grpc.stub.ProductProto;

/** MapStruct mapper for gRPC product DTOs. */
@Mapper(componentModel = "spring", imports = BigDecimal.class)
public interface ProductGrpcMapper {

    /**
     * Maps a proto create request to a create command.
     *
     * @param request proto request
     * @return create command
     */
    @Mapping(target = "inPrice", expression = "java(parseDecimal(request.inPrice()))")
    @Mapping(target = "outPrice", expression = "java(parseDecimal(request.outPrice()))")
    @Mapping(target = "vatRate", expression = "java(parseDecimal(request.vatRate()))")
    CreateProductCommand toCreateCommand(ProductProto.CreateProductRequest request);

    /**
     * Maps a proto update request to an update command.
     *
     * @param request proto request
     * @return update command
     */
    @Mapping(target = "id", source = "productId")
    @Mapping(target = "inPrice", expression = "java(parseDecimal(request.inPrice()))")
    @Mapping(target = "outPrice", expression = "java(parseDecimal(request.outPrice()))")
    @Mapping(target = "vatRate", expression = "java(parseDecimal(request.vatRate()))")
    UpdateProductCommand toUpdateCommand(ProductProto.UpdateProductRequest request);

    /**
     * Maps an application result to a proto response.
     *
     * @param result product result
     * @return proto response
     */
    @Mapping(target = "inPrice", expression = "java(toString(result.inPrice()))")
    @Mapping(target = "outPrice", expression = "java(toString(result.outPrice()))")
    ProductProto.ProductResponse toProtoResponse(ProductResult result);

    /**
     * Parses nullable decimal strings.
     *
     * @param value string value
     * @return parsed decimal or null
     */
    default BigDecimal parseDecimal(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return new BigDecimal(value);
    }

    /**
     * Formats nullable decimals.
     *
     * @param value decimal value
     * @return string value
     */
    default String toString(BigDecimal value) {
        return value == null ? "" : value.toPlainString();
    }
}
