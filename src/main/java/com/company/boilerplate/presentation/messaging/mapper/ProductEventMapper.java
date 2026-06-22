package com.company.boilerplate.presentation.messaging.mapper;

import org.mapstruct.Mapper;

import com.company.boilerplate.domain.catalog.command.CreateProductCommand;
import com.company.boilerplate.domain.group.command.AssignProductsCommand;
import com.company.boilerplate.presentation.messaging.event.ProductCreatedEvent;
import com.company.boilerplate.presentation.messaging.event.ProductGroupAssignedEvent;

/** MapStruct mapper for inbound Kafka events. */
@Mapper(componentModel = "spring")
public interface ProductEventMapper {

    /**
     * Maps a product created event to a create command.
     *
     * @param event inbound event
     * @return create command
     */
    CreateProductCommand toCreateCommand(ProductCreatedEvent event);

    /**
     * Maps a product-group assignment event to a command.
     *
     * @param event inbound event
     * @return assign command
     */
    AssignProductsCommand toAssignCommand(ProductGroupAssignedEvent event);
}
