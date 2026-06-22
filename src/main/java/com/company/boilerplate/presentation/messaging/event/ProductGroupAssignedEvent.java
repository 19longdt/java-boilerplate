package com.company.boilerplate.presentation.messaging.event;

import java.util.List;

/** Kafka event emitted when products are assigned to a group. */
public record ProductGroupAssignedEvent(int comId, int groupId, List<Integer> productIds) {}
