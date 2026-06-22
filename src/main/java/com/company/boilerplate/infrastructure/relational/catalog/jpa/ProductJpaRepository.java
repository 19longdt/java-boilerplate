package com.company.boilerplate.infrastructure.relational.catalog.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.company.boilerplate.infrastructure.relational.catalog.entity.ProductJpaEntity;

/** Internal Spring Data JPA repository for products — combines derived queries with custom fragment. */
public interface ProductJpaRepository extends JpaRepository<ProductJpaEntity, Integer>, ProductJpaRepositoryCustom {

    /**
     * Checks whether a product code exists for a company.
     *
     * @param comId company identifier
     * @param code product code
     * @return true when the code exists
     */
    boolean existsByComIdAndCode(int comId, String code);
}
