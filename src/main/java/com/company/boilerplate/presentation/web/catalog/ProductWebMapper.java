package com.company.boilerplate.presentation.web.catalog;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.company.boilerplate.domain.catalog.command.CreateProductCommand;
import com.company.boilerplate.domain.catalog.command.UpdateProductCommand;
import com.company.boilerplate.domain.catalog.model.ProductResult;
import com.company.boilerplate.domain.catalog.model.ProductSummaryResult;
import com.company.boilerplate.domain.group.command.AssignProductsCommand;
import com.company.boilerplate.presentation.web.catalog.dto.ProductCreateRequest;
import com.company.boilerplate.presentation.web.catalog.dto.ProductResponse;
import com.company.boilerplate.presentation.web.catalog.dto.ProductSummaryResponse;
import com.company.boilerplate.presentation.web.catalog.dto.ProductUpdateRequest;
import com.company.boilerplate.presentation.web.group.dto.ProductAssignGroupRequest;

/** MapStruct mapper for REST product DTOs. */
@Mapper(componentModel = "spring")
public interface ProductWebMapper {

    /**
     * Maps a create request to a create command.
     *
     * @param request validated request
     * @return create command
     */
    CreateProductCommand toCreateCommand(ProductCreateRequest request);

    /**
     * Maps an update request to an update command.
     *
     * @param id product identifier
     * @param request validated request
     * @return update command
     */
    @Mapping(target = "id", source = "id")
    UpdateProductCommand toUpdateCommand(int id, ProductUpdateRequest request);

    /**
     * Maps a group assignment request to an application command.
     *
     * @param request validated request
     * @return assign command
     */
    AssignProductsCommand toAssignCommand(ProductAssignGroupRequest request);

    /**
     * Maps a product result to a response DTO.
     *
     * @param result product result
     * @return response DTO
     */
    ProductResponse toResponse(ProductResult result);

    /**
     * Maps a product summary result to a response DTO.
     *
     * @param result product summary result
     * @return response DTO
     */
    ProductSummaryResponse toSummaryResponse(ProductSummaryResult result);
}
