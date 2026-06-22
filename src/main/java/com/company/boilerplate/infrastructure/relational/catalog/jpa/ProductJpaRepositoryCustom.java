package com.company.boilerplate.infrastructure.relational.catalog.jpa;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.company.boilerplate.domain.catalog.model.ProductLightResult;
import com.company.boilerplate.domain.catalog.model.ProductSummaryResult;
import com.company.boilerplate.domain.catalog.query.ProductFilterQuery;

/** Spring Data JPA custom fragment for product queries that require dynamic JPQL or EntityManager. */
public interface ProductJpaRepositoryCustom {

    /**
     * Filters products with optional predicates.
     *
     * @param query filter criteria
     * @param pageable page request
     * @return paged product summaries
     */
    Page<ProductSummaryResult> findByFilter(ProductFilterQuery query, Pageable pageable);

    /**
     * Returns a lightweight projection for lookup use cases.
     *
     * @param comId company identifier
     * @return lightweight product list ordered by name
     */
    List<ProductLightResult> findLightByComId(int comId);
}
