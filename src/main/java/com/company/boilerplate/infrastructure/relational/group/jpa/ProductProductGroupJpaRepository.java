package com.company.boilerplate.infrastructure.relational.group.jpa;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.company.boilerplate.infrastructure.relational.group.entity.ProductProductGroupJpaEntity;

/** Internal Spring Data JPA repository for product-group assignments. */
public interface ProductProductGroupJpaRepository extends JpaRepository<ProductProductGroupJpaEntity, Integer> {

    /**
     * Finds assignments by product id.
     *
     * @param productId product identifier
     * @return assignments
     */
    List<ProductProductGroupJpaEntity> findByProductId(int productId);

    /**
     * Finds assignments by group id.
     *
     * @param productGroupId group identifier
     * @return assignments
     */
    List<ProductProductGroupJpaEntity> findByProductGroupId(int productGroupId);

    /**
     * Deletes one assignment.
     *
     * @param productId product identifier
     * @param productGroupId group identifier
     */
    void deleteByProductIdAndProductGroupId(int productId, int productGroupId);

    /**
     * Checks whether an assignment exists.
     *
     * @param productId product identifier
     * @param productGroupId group identifier
     * @return {@code true} when it exists
     */
    boolean existsByProductIdAndProductGroupId(int productId, int productGroupId);
}
