package com.company.boilerplate.domain.group.model;

import java.time.LocalDateTime;

/** Result that represents one product group. */
public record ProductGroupResult(
        int id,
        int comId,
        String name,
        String code,
        String description,
        Integer creator,
        Integer updater,
        LocalDateTime createTime,
        LocalDateTime updateTime,
        String normalizedName,
        Long parentId) {}
