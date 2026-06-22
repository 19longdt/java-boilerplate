package com.company.boilerplate.infrastructure.relational.unit.adapter;

import java.time.LocalDateTime;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.company.boilerplate.domain.unit.command.SaveProductUnitCommand;
import com.company.boilerplate.domain.unit.model.ProductUnitResult;
import com.company.boilerplate.infrastructure.relational.unit.entity.ProductUnitJpaEntity;

/** MapStruct mapper between product-unit JPA entities and unit domain models. */
@Mapper(componentModel = "spring")
public interface ProductUnitJpaMapper {

    /**
     * Creates a new unit entity from a save command.
     *
     * @param command save command
     * @param now current timestamp
     * @return new unit entity
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "creator", source = "command.creator")
    @Mapping(target = "updater", source = "command.creator")
    @Mapping(target = "createTime", source = "now")
    @Mapping(target = "updateTime", source = "now")
    ProductUnitJpaEntity toNewEntity(SaveProductUnitCommand command, LocalDateTime now);

    /**
     * Maps an entity to the unit result.
     *
     * @param entity unit entity
     * @return domain result
     */
    ProductUnitResult toResult(ProductUnitJpaEntity entity);
}
