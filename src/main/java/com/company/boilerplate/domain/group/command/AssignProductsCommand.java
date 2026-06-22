package com.company.boilerplate.domain.group.command;

import java.util.List;

/** Command to assign multiple products to a group. */
public record AssignProductsCommand(int comId, int groupId, List<Integer> productIds, int creator) {}
