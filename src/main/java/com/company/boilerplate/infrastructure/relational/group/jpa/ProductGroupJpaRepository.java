package com.company.boilerplate.infrastructure.relational.group.jpa;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.company.boilerplate.infrastructure.relational.group.entity.ProductGroupJpaEntity;

/** Internal Spring Data JPA repository for product groups. */
public interface ProductGroupJpaRepository extends JpaRepository<ProductGroupJpaEntity, Integer> {

    /**
     * Checks whether a group code exists for a company.
     *
     * @param comId company identifier
     * @param code group code
     * @return true when exists
     */
    boolean existsByComIdAndCode(int comId, String code);

    /**
     * Finds all groups for a company.
     *
     * @param comId company identifier
     * @return group list
     */
    List<ProductGroupJpaEntity> findByComId(int comId);

    /**
     * Finds direct children by parent id.
     *
     * @param parentId parent group identifier
     * @return child groups
     */
    List<ProductGroupJpaEntity> findByParentId(Long parentId);

    /**
     * Checks whether a group has any direct child groups.
     *
     * @param parentId parent group identifier
     * @return true when children exist
     */
    boolean existsByParentId(Long parentId);
}
