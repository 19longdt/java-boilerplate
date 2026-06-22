package com.company.boilerplate.infrastructure.relational.group.adapter;

import java.time.LocalDateTime;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.company.boilerplate.infrastructure.relational.group.entity.ProductProductGroupJpaEntity;

/** MapStruct mapper for product-group link entities. */
@Mapper(componentModel = "spring")
public interface ProductProductGroupJpaMapper {

    /**
     * Creates a new product-group link entity.
     *
     * @param productId product identifier
     * @param groupId group identifier
     * @param creator user identifier
     * @param now current timestamp
     * @return new link entity
     */
    @SuppressWarnings("checkstyle:ParameterNumber")
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "productId", source = "productId")
    @Mapping(target = "productGroupId", source = "groupId")
    @Mapping(target = "creator", source = "creator")
    @Mapping(target = "updater", source = "creator")
    @Mapping(target = "createTime", source = "now")
    @Mapping(target = "updateTime", source = "now")
    ProductProductGroupJpaEntity toNewEntity(int productId, int groupId, int creator, LocalDateTime now);
}
