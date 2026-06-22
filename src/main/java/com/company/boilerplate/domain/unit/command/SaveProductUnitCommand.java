package com.company.boilerplate.domain.unit.command;

/** Command to create a product unit. */
public record SaveProductUnitCommand(
        int comId, String name, String description, Integer ebId, Boolean active, Integer creator) {}
