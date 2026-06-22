package com.company.boilerplate.domain.unit.repository;

import java.util.List;
import java.util.Optional;

import com.company.boilerplate.domain.unit.command.SaveProductUnitCommand;
import com.company.boilerplate.domain.unit.model.ProductUnitResult;

/** Repository contract for product units. */
public interface ProductUnitRepository {

    /**
     * Finds a unit by id.
     *
     * @param id unit identifier
     * @return unit when present
     */
    Optional<ProductUnitResult> findById(int id);

    /**
     * Finds all units for a company.
     *
     * @param comId company identifier
     * @return units
     */
    List<ProductUnitResult> findByComId(int comId);

    /**
     * Checks whether a unit name already exists in a company.
     *
     * @param comId company identifier
     * @param name unit name
     * @return {@code true} when the name exists
     */
    boolean existsByComIdAndName(int comId, String name);

    /**
     * Saves a new product unit.
     *
     * @param command validated save command
     * @return persisted unit
     */
    ProductUnitResult save(SaveProductUnitCommand command);
}
