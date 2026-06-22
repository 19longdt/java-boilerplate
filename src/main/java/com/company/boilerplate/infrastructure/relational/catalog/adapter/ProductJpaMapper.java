package com.company.boilerplate.infrastructure.relational.catalog.adapter;

import java.time.LocalDateTime;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import com.company.boilerplate.domain.catalog.command.CreateProductCommand;
import com.company.boilerplate.domain.catalog.command.UpdateProductCommand;
import com.company.boilerplate.domain.catalog.model.ProductResult;
import com.company.boilerplate.domain.catalog.model.ProductSummaryResult;
import com.company.boilerplate.infrastructure.relational.catalog.entity.ProductJpaEntity;

/** MapStruct mapper between product JPA entities and catalog domain models. */
@Mapper(componentModel = "spring")
public interface ProductJpaMapper {

    /**
     * Creates a new entity from a create command.
     *
     * @param command create command
     * @param now current timestamp
     * @return new JPA entity
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "inventoryId", ignore = true)
    @Mapping(target = "inventoryCount", ignore = true)
    @Mapping(target = "creator", source = "command.creator")
    @Mapping(target = "updater", source = "command.creator")
    @Mapping(target = "createTime", source = "now")
    @Mapping(target = "updateTime", source = "now")
    ProductJpaEntity toNewEntity(CreateProductCommand command, LocalDateTime now);

    /**
     * Applies an update command to an existing entity.
     *
     * @param entity existing entity
     * @param command update command
     * @param now current timestamp
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "inventoryId", ignore = true)
    @Mapping(target = "inventoryCount", ignore = true)
    @Mapping(target = "creator", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updater", source = "command.updater")
    @Mapping(target = "updateTime", source = "now")
    void applyUpdate(@MappingTarget ProductJpaEntity entity, UpdateProductCommand command, LocalDateTime now);

    /**
     * Maps an entity to the full product result.
     *
     * @param entity product entity
     * @return domain result
     */
    ProductResult toResult(ProductJpaEntity entity);

    /**
     * Maps an entity to the lightweight summary result.
     *
     * @param entity product entity
     * @return summary result
     */
    ProductSummaryResult toSummaryResult(ProductJpaEntity entity);
}
