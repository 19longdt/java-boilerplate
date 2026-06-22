package com.company.boilerplate.domain.unit.model;

import java.time.LocalDateTime;

/** Result representing one product unit. */
public record ProductUnitResult(
        int id,
        int comId,
        String name,
        String description,
        Integer ebId,
        Boolean active,
        LocalDateTime createTime,
        Integer updater,
        LocalDateTime updateTime,
        Integer creator) {}
