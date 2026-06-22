package com.company.boilerplate.domain.group.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.company.boilerplate.domain.group.command.CreateGroupCommand;
import com.company.boilerplate.domain.group.model.ProductGroupResult;

/** Repository contract for product groups. */
public interface ProductGroupRepository {

    /**
     * Finds a group by id.
     *
     * @param id group identifier
     * @return matching group when present
     */
    Optional<ProductGroupResult> findById(int id);

    /**
     * Checks whether a group code already exists in a company.
     *
     * @param comId company identifier
     * @param code group code
     * @return {@code true} when the code already exists
     */
    boolean existsByComIdAndCode(int comId, String code);

    /**
     * Saves a new group.
     *
     * @param command validated create command
     * @return persisted group result
     */
    ProductGroupResult save(CreateGroupCommand command);

    /**
     * Finds all groups for a company.
     *
     * @param comId company identifier
     * @return flat group list
     */
    List<ProductGroupResult> findByComId(int comId);

    /**
     * Finds direct children by parent id.
     *
     * @param parentId parent identifier
     * @return direct child groups
     */
    List<ProductGroupResult> findByParentId(Long parentId);

    /**
     * Checks whether a group has children.
     *
     * @param groupId group identifier
     * @return {@code true} when the group has children
     */
    boolean hasChildren(int groupId);

    /**
     * Checks whether a group has product links.
     *
     * @param groupId group identifier
     * @return {@code true} when the group has product links
     */
    boolean hasProductLinks(int groupId);

    /**
     * Finds groups by a set of ids.
     *
     * @param ids group identifiers
     * @return matching groups
     */
    List<ProductGroupResult> findByIds(Collection<Integer> ids);

    /**
     * Deletes a group.
     *
     * @param groupId group identifier
     */
    void delete(int groupId);
}
