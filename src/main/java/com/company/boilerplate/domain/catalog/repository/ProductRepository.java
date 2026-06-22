package com.company.boilerplate.domain.catalog.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.company.boilerplate.domain.catalog.command.CreateProductCommand;
import com.company.boilerplate.domain.catalog.command.UpdateProductCommand;
import com.company.boilerplate.domain.catalog.model.ProductLightResult;
import com.company.boilerplate.domain.catalog.model.ProductResult;
import com.company.boilerplate.domain.catalog.model.ProductSummaryResult;
import com.company.boilerplate.domain.catalog.query.ProductFilterQuery;

/** Relational repository contract for product write and read-by-id operations. */
public interface ProductRepository {

    /**
     * Finds a product by id.
     *
     * @param id product identifier
     * @return matching product when present
     */
    Optional<ProductResult> findById(int id);

    /**
     * Checks whether a code already exists in the same company.
     *
     * @param comId company identifier
     * @param code product code to check
     * @return {@code true} when the code already exists
     */
    boolean existsByComIdAndCode(int comId, String code);

    /**
     * Creates a product.
     *
     * @param command validated creation command
     * @return persisted product result
     */
    ProductResult save(CreateProductCommand command);

    /**
     * Updates a product.
     *
     * @param command validated update command
     * @return updated product result
     */
    ProductResult update(UpdateProductCommand command);

    /**
     * Updates the active flag of a product.
     *
     * @param id product identifier
     * @param active new active value
     */
    void updateActive(int id, boolean active);

    /**
     * Finds products using simple RDBMS filters.
     *
     * @param query filter query
     * @param pageable page request
     * @return paged product summary
     */
    Page<ProductSummaryResult> findByFilter(ProductFilterQuery query, Pageable pageable);

    /**
     * Returns lightweight products for lookup use cases.
     *
     * @param comId company identifier
     * @return lightweight products
     */
    List<ProductLightResult> findLightByComId(int comId);

    /**
     * Finds products by ids.
     *
     * @param ids product identifiers
     * @return resolved products
     */
    List<ProductResult> findByIds(Collection<Integer> ids);
}
