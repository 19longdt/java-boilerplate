package com.company.boilerplate.infrastructure.relational.group.adapter;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.Locale;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.company.boilerplate.domain.group.command.CreateGroupCommand;
import com.company.boilerplate.domain.group.model.ProductGroupResult;
import com.company.boilerplate.infrastructure.relational.group.entity.ProductGroupJpaEntity;

/** MapStruct mapper between product-group JPA entities and group domain models. */
@Mapper(componentModel = "spring")
public interface ProductGroupJpaMapper {

    /**
     * Creates a new entity from a create-group command.
     *
     * @param command create command
     * @param now current timestamp
     * @return new group entity
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "creator", source = "command.creator")
    @Mapping(target = "updater", source = "command.creator")
    @Mapping(target = "createTime", source = "now")
    @Mapping(target = "updateTime", source = "now")
    @Mapping(target = "normalizedName", expression = "java(normalizeName(command.name()))")
    ProductGroupJpaEntity toNewEntity(CreateGroupCommand command, LocalDateTime now);

    /**
     * Maps an entity to the group result.
     *
     * @param entity group entity
     * @return domain result
     */
    ProductGroupResult toResult(ProductGroupJpaEntity entity);

    /**
     * Normalizes a group name for persisted search/display helpers.
     *
     * @param value raw group name
     * @return normalized name
     */
    default String normalizeName(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .trim()
                .toUpperCase(Locale.ROOT);
    }
}
