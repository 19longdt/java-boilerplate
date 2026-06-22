package com.company.boilerplate.infrastructure.relational.unit.jpa;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.company.boilerplate.infrastructure.relational.unit.entity.ProductUnitJpaEntity;

/** Internal Spring Data JPA repository for product units. */
public interface ProductUnitJpaRepository extends JpaRepository<ProductUnitJpaEntity, Integer> {

    /**
     * Finds units by company id.
     *
     * @param comId company identifier
     * @return units
     */
    List<ProductUnitJpaEntity> findByComId(int comId);

    /**
     * Checks whether a unit name exists for a company.
     *
     * @param comId company identifier
     * @param name unit name
     * @return {@code true} when it exists
     */
    boolean existsByComIdAndName(int comId, String name);
}
