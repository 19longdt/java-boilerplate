package com.company.boilerplate.domain.group.repository;

import java.util.List;

/** Repository contract for product-group assignments. */
public interface ProductProductGroupRepository {

    /**
     * Creates one product-group assignment.
     *
     * @param productId product identifier
     * @param groupId group identifier
     * @param creator actor identifier
     */
    void assign(int productId, int groupId, int creator);

    /**
     * Removes one product-group assignment.
     *
     * @param productId product identifier
     * @param groupId group identifier
     */
    void unassign(int productId, int groupId);

    /**
     * Finds group ids assigned to a product.
     *
     * @param productId product identifier
     * @return assigned group ids
     */
    List<Integer> findGroupIdsByProductId(int productId);

    /**
     * Finds product ids assigned to a group.
     *
     * @param groupId group identifier
     * @return assigned product ids
     */
    List<Integer> findProductIdsByGroupId(int groupId);

    /**
     * Checks whether a product-group assignment exists.
     *
     * @param productId product identifier
     * @param groupId group identifier
     * @return {@code true} when the assignment exists
     */
    boolean exists(int productId, int groupId);
}
