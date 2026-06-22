package com.company.boilerplate.domain.unit.repository;

import java.util.List;
import java.util.Optional;

import com.company.boilerplate.domain.unit.command.SaveProductProductUnitCommand;
import com.company.boilerplate.domain.unit.model.ProductProductUnitResult;

/** Repository contract for product-unit links. */
public interface ProductProductUnitRepository {

    /**
     * Finds all unit links for a product.
     *
     * @param productId product identifier
     * @return unit links
     */
    List<ProductProductUnitResult> findByProductId(int productId);

    /**
     * Finds the primary unit link for a product.
     *
     * @param productId product identifier
     * @return primary unit when present
     */
    Optional<ProductProductUnitResult> findPrimaryByProductId(int productId);

    /**
     * Saves all links for a product after replacement.
     *
     * @param productId product identifier
     * @param units units to persist
     */
    void saveAll(int productId, List<SaveProductProductUnitCommand> units);

    /**
     * Deletes all links for a product.
     *
     * @param productId product identifier
     */
    void deleteByProductId(int productId);
}
