package com.company.boilerplate.presentation.web.group;

import org.mapstruct.Mapper;

import com.company.boilerplate.domain.group.command.CreateGroupCommand;
import com.company.boilerplate.domain.group.model.ProductGroupResult;
import com.company.boilerplate.presentation.web.group.dto.ProductGroupCreateRequest;
import com.company.boilerplate.presentation.web.group.dto.ProductGroupResponse;

/** MapStruct mapper for group web DTOs. */
@Mapper(componentModel = "spring")
public interface ProductGroupWebMapper {

    /**
     * Maps a create request to a command.
     *
     * @param request request DTO
     * @return application command
     */
    CreateGroupCommand toCreateCommand(ProductGroupCreateRequest request);

    /**
     * Maps a result to a response.
     *
     * @param result application result
     * @return response DTO
     */
    ProductGroupResponse toResponse(ProductGroupResult result);
}
