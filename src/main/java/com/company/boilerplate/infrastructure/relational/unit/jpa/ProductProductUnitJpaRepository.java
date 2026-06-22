package com.company.boilerplate.infrastructure.relational.unit.jpa;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.company.boilerplate.infrastructure.relational.unit.entity.ProductProductUnitJpaEntity;

/** Internal Spring Data JPA repository for product-unit links. */
public interface ProductProductUnitJpaRepository extends JpaRepository<ProductProductUnitJpaEntity, Integer> {

    /**
     * Finds all unit links for a product.
     *
     * @param productId product identifier
     * @return unit links
     */
    List<ProductProductUnitJpaEntity> findByProductId(int productId);

    /**
     * Deletes all unit links for a product.
     *
     * @param productId product identifier
     */
    void deleteByProductId(int productId);

    /**
     * Finds the primary unit link for a product.
     *
     * @param productId product identifier
     * @return primary unit when present
     */
    Optional<ProductProductUnitJpaEntity> findByProductIdAndIsPrimaryTrue(int productId);
}
