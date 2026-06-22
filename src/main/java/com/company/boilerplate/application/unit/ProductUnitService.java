package com.company.boilerplate.application.unit;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.company.boilerplate.common.exception.CommonErrorCode;
import com.company.boilerplate.common.util.Guard;
import com.company.boilerplate.domain.catalog.exception.ProductErrorCode;
import com.company.boilerplate.domain.catalog.model.ProductResult;
import com.company.boilerplate.domain.catalog.repository.ProductRepository;
import com.company.boilerplate.domain.exception.BadRequestException;
import com.company.boilerplate.domain.exception.ConflictException;
import com.company.boilerplate.domain.exception.NotFoundException;
import com.company.boilerplate.domain.unit.command.SaveProductProductUnitCommand;
import com.company.boilerplate.domain.unit.command.SaveProductUnitCommand;
import com.company.boilerplate.domain.unit.exception.UnitErrorCode;
import com.company.boilerplate.domain.unit.model.ProductProductUnitResult;
import com.company.boilerplate.domain.unit.model.ProductUnitResult;
import com.company.boilerplate.domain.unit.repository.ProductProductUnitRepository;
import com.company.boilerplate.domain.unit.repository.ProductUnitRepository;

/** Handles product units and product-unit links. */
@Service
public class ProductUnitService {

    private static final long EXACTLY_ONE_PRIMARY = 1L;

    private final ProductUnitRepository productUnitRepository;
    private final ProductProductUnitRepository productProductUnitRepository;
    private final ProductRepository productRepository;

    /**
     * Creates the service with repository dependencies.
     *
     * @param productUnitRepository unit repository
     * @param productProductUnitRepository product-unit repository
     * @param productRepository product repository
     */
    public ProductUnitService(
            ProductUnitRepository productUnitRepository,
            ProductProductUnitRepository productProductUnitRepository,
            ProductRepository productRepository) {
        this.productUnitRepository = productUnitRepository;
        this.productProductUnitRepository = productProductUnitRepository;
        this.productRepository = productRepository;
    }

    /**
     * Creates a product unit.
     *
     * @param command save command
     * @return persisted unit
     * @throws BadRequestException when comId or name is invalid
     * @throws ConflictException when the unit name already exists in the company
     */
    @Transactional
    public ProductUnitResult createUnit(SaveProductUnitCommand command) {
        Guard.positive(command.comId(), () -> new BadRequestException(CommonErrorCode.INVALID_COMPANY));
        Guard.notBlank(command.name(), () -> new BadRequestException(UnitErrorCode.INVALID_NAME));
        if (productUnitRepository.existsByComIdAndName(command.comId(), command.name())) {
            throw new ConflictException(UnitErrorCode.NAME_DUPLICATE);
        }
        return productUnitRepository.save(command);
    }

    /**
     * Loads units by company.
     *
     * @param comId company identifier
     * @return units
     * @throws BadRequestException when comId is not positive
     */
    @Transactional(readOnly = true)
    public List<ProductUnitResult> getUnitsByComId(int comId) {
        Guard.positive(comId, () -> new BadRequestException(CommonErrorCode.INVALID_COMPANY));
        return productUnitRepository.findByComId(comId);
    }

    /**
     * Replaces all unit links of a product.
     *
     * @param productId product identifier
     * @param units incoming links
     * @return persisted unit links
     */
    @Transactional
    public List<ProductProductUnitResult> saveProductUnits(int productId, List<SaveProductProductUnitCommand> units) {
        ProductResult product = getExistingProduct(productId);
        validateProductUnits(product, units);
        productProductUnitRepository.deleteByProductId(productId);
        productProductUnitRepository.saveAll(productId, units);
        return productProductUnitRepository.findByProductId(productId);
    }

    /**
     * Loads all unit links of a product.
     *
     * @param productId product identifier
     * @return unit links
     */
    @Transactional(readOnly = true)
    public List<ProductProductUnitResult> getProductUnits(int productId) {
        getExistingProduct(productId);
        return productProductUnitRepository.findByProductId(productId);
    }

    /**
     * Loads the primary unit of a product.
     *
     * @param productId product identifier
     * @return primary unit when present
     */
    @Transactional(readOnly = true)
    public Optional<ProductProductUnitResult> getPrimaryUnit(int productId) {
        getExistingProduct(productId);
        return productProductUnitRepository.findPrimaryByProductId(productId);
    }

    private void validateProductUnits(ProductResult product, List<SaveProductProductUnitCommand> units) {
        Guard.notEmpty(units, () -> new BadRequestException(UnitErrorCode.INVALID_LIST));
        long primaryCount = units.stream()
                .filter(unit -> Boolean.TRUE.equals(unit.isPrimary()))
                .count();
        if (primaryCount != EXACTLY_ONE_PRIMARY) {
            throw new BadRequestException(UnitErrorCode.INVALID_PRIMARY);
        }
        for (SaveProductProductUnitCommand unit : units) {
            validateSingleUnit(product, unit);
        }
    }

    private void validateSingleUnit(ProductResult product, SaveProductProductUnitCommand unit) {
        if (unit.productId() != product.id()) {
            throw new BadRequestException(UnitErrorCode.PRODUCT_ID_MISMATCH);
        }
        if (unit.comId() != product.comId()) {
            throw new BadRequestException(UnitErrorCode.PRODUCT_COMPANY_MISMATCH);
        }
        Guard.positive(unit.convertRate(), () -> new BadRequestException(UnitErrorCode.INVALID_CONVERT_RATE));
        ProductUnitResult productUnit = productUnitRepository
                .findById(unit.productUnitId())
                .orElseThrow(() -> new NotFoundException(UnitErrorCode.NOT_FOUND, unit.productUnitId()));
        if (productUnit.comId() != product.comId()) {
            throw new BadRequestException(UnitErrorCode.COMPANY_MISMATCH);
        }
    }

    private ProductResult getExistingProduct(int productId) {
        return productRepository
                .findById(productId)
                .orElseThrow(() -> new NotFoundException(ProductErrorCode.NOT_FOUND, productId));
    }
}
