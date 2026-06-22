package com.company.boilerplate.domain.group.command;

/** Command to create a product group. */
public record CreateGroupCommand(
        int comId, String code, String name, String description, Long parentId, Integer creator) {}
