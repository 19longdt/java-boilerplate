package com.company.boilerplate.infrastructure.relational.unit.adapter;

import java.time.LocalDateTime;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.company.boilerplate.domain.unit.command.SaveProductProductUnitCommand;
import com.company.boilerplate.domain.unit.model.ProductProductUnitResult;
import com.company.boilerplate.infrastructure.relational.unit.entity.ProductProductUnitJpaEntity;

/** MapStruct mapper for product-unit link entities and domain models. */
@Mapper(componentModel = "spring")
public interface ProductProductUnitJpaMapper {

    /**
     * Creates a new product-unit link entity from a save command.
     *
     * @param productId product identifier
     * @param unit save command
     * @param now current timestamp
     * @return new product-unit entity
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "productId", source = "productId")
    @Mapping(target = "comId", source = "unit.comId")
    @Mapping(target = "productUnitId", source = "unit.productUnitId")
    @Mapping(target = "unitName", source = "unit.unitName")
    @Mapping(target = "isPrimary", source = "unit.isPrimary")
    @Mapping(target = "convertRate", source = "unit.convertRate")
    @Mapping(target = "formula", source = "unit.formula")
    @Mapping(target = "purchasePrice", source = "unit.purchasePrice")
    @Mapping(target = "salePrice", source = "unit.salePrice")
    @Mapping(target = "directSale", source = "unit.directSale")
    @Mapping(target = "description", source = "unit.description")
    @Mapping(target = "onHand", source = "unit.onHand")
    @Mapping(target = "unitNormalizedName", source = "unit.unitNormalizedName")
    @Mapping(target = "barCode", source = "unit.barCode")
    @Mapping(target = "productName", source = "unit.productName")
    @Mapping(target = "normalizedName", source = "unit.normalizedName")
    @Mapping(target = "creator", source = "unit.creator")
    @Mapping(target = "updater", expression = "java(unit.updater() != null ? unit.updater() : unit.creator())")
    @Mapping(target = "createTime", source = "now")
    @Mapping(target = "updateTime", source = "now")
    ProductProductUnitJpaEntity toNewEntity(int productId, SaveProductProductUnitCommand unit, LocalDateTime now);

    /**
     * Maps an entity to the product-unit result.
     *
     * @param entity product-unit entity
     * @return domain result
     */
    ProductProductUnitResult toResult(ProductProductUnitJpaEntity entity);
}
