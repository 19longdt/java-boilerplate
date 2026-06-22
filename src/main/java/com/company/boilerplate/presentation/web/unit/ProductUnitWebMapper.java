package com.company.boilerplate.presentation.web.unit;

import java.util.List;

import org.mapstruct.Mapper;

import com.company.boilerplate.domain.unit.command.SaveProductProductUnitCommand;
import com.company.boilerplate.domain.unit.command.SaveProductUnitCommand;
import com.company.boilerplate.domain.unit.model.ProductProductUnitResult;
import com.company.boilerplate.domain.unit.model.ProductUnitResult;
import com.company.boilerplate.presentation.web.unit.dto.ProductProductUnitRequest;
import com.company.boilerplate.presentation.web.unit.dto.ProductProductUnitResponse;
import com.company.boilerplate.presentation.web.unit.dto.ProductUnitCreateRequest;
import com.company.boilerplate.presentation.web.unit.dto.ProductUnitResponse;

/** MapStruct mapper for unit web DTOs. */
@Mapper(componentModel = "spring")
public interface ProductUnitWebMapper {

    /**
     * Maps a create request to a command.
     *
     * @param request request DTO
     * @return application command
     */
    SaveProductUnitCommand toCreateCommand(ProductUnitCreateRequest request);

    /**
     * Maps product-unit requests to commands.
     *
     * @param requests request DTOs
     * @return application commands
     */
    List<SaveProductProductUnitCommand> toProductUnitCommands(List<ProductProductUnitRequest> requests);

    /**
     * Maps a unit result to a response.
     *
     * @param result application result
     * @return response DTO
     */
    ProductUnitResponse toResponse(ProductUnitResult result);

    /**
     * Maps a product-unit result to a response.
     *
     * @param result application result
     * @return response DTO
     */
    ProductProductUnitResponse toResponse(ProductProductUnitResult result);
}
