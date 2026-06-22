package com.company.boilerplate.application.catalog;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.company.boilerplate.application.catalog.event.ProductCacheEvictEvent;
import com.company.boilerplate.application.port.client.ExternalInventoryPort;
import com.company.boilerplate.application.port.client.dto.InventoryQuery;
import com.company.boilerplate.application.port.client.dto.InventorySnapshot;
import com.company.boilerplate.application.port.tenant.TenantResolver;
import com.company.boilerplate.common.exception.CommonErrorCode;
import com.company.boilerplate.common.util.Guard;
import com.company.boilerplate.domain.catalog.command.CreateProductCommand;
import com.company.boilerplate.domain.catalog.command.UpdateProductCommand;
import com.company.boilerplate.domain.catalog.exception.ProductErrorCode;
import com.company.boilerplate.domain.catalog.model.ProductLightResult;
import com.company.boilerplate.domain.catalog.model.ProductResult;
import com.company.boilerplate.domain.catalog.model.ProductSummaryResult;
import com.company.boilerplate.domain.catalog.query.ProductFilterQuery;
import com.company.boilerplate.domain.catalog.query.ProductSearchQuery;
import com.company.boilerplate.domain.catalog.repository.ProductRepository;
import com.company.boilerplate.domain.catalog.repository.ProductSearchRepository;
import com.company.boilerplate.domain.exception.BadRequestException;
import com.company.boilerplate.domain.exception.ConflictException;
import com.company.boilerplate.domain.exception.NotFoundException;

/**
 * Handles core catalog CRUD, active toggle, filter, and search.
 */
@Service
public class ProductCatalogService {

    private final ProductRepository productRepository;
    private final ProductSearchRepository productSearchRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final TenantResolver tenantResolver;
    private final ExternalInventoryPort externalInventoryPort;

    /**
     * Creates a new catalog service.
     *
     * @param productRepository relational product store
     * @param productSearchRepository full-text search store
     * @param eventPublisher Spring application event bus
     * @param tenantResolver resolves the current tenant for cache key scoping
     * @param externalInventoryPort outbound port for live inventory data
     */
    @SuppressWarnings("checkstyle:ParameterNumber")
    public ProductCatalogService(
            ProductRepository productRepository,
            ProductSearchRepository productSearchRepository,
            ApplicationEventPublisher eventPublisher,
            TenantResolver tenantResolver,
            ExternalInventoryPort externalInventoryPort) {
        this.productRepository = productRepository;
        this.productSearchRepository = productSearchRepository;
        this.eventPublisher = eventPublisher;
        this.tenantResolver = tenantResolver;
        this.externalInventoryPort = externalInventoryPort;
    }

    /**
     * Creates a new product.
     *
     * @param command validated creation command
     * @return persisted product
     * @throws BadRequestException when comId, code, name, or prices are invalid
     * @throws ConflictException   when the product code already exists in the company
     */
    @Transactional
    public ProductResult createProduct(CreateProductCommand command) {
        validateProductFields(command.comId(), command.code(), command.name(), command.inPrice(), command.outPrice());
        ensureCodeUnique(command.comId(), command.code());
        ProductResult product = productRepository.save(command);
        eventPublisher.publishEvent(new ProductCacheEvictEvent(product.comId(), product.id()));
        return product;
    }

    /**
     * Updates mutable product fields.
     *
     * @param command validated update command
     * @return updated product
     * @throws BadRequestException when comId, code, name, or prices are invalid
     * @throws NotFoundException   when the product does not exist
     */
    @Transactional
    public ProductResult updateProduct(UpdateProductCommand command) {
        ProductResult existing = getById(command.id());
        validateProductFields(command.comId(), command.code(), command.name(), command.inPrice(), command.outPrice());
        if (existing.comId() != command.comId()) {
            throw new BadRequestException(ProductErrorCode.COMPANY_MISMATCH);
        }
        if (!existing.code().equals(command.code())) {
            ensureCodeUnique(command.comId(), command.code());
        }
        ProductResult updated = productRepository.update(command);
        eventPublisher.publishEvent(new ProductCacheEvictEvent(updated.comId(), updated.id()));
        return updated;
    }

    /**
     * Updates the active flag of a product.
     *
     * @param id     product identifier
     * @param active target active value
     */
    @Transactional
    public void updateActive(int id, boolean active) {
        ProductResult existing = getById(id);
        productRepository.updateActive(id, active);
        eventPublisher.publishEvent(new ProductCacheEvictEvent(existing.comId(), existing.id()));
    }

    /**
     * Loads a product by id.
     *
     * @param id product identifier
     * @return product result
     */
    @Cacheable(value = "products", key = "#root.methodName + ':' + #root.target.tenantResolver.current() + ':' + #id")
    @Transactional(readOnly = true)
    public ProductResult getById(int id) {
        ProductResult product =
                productRepository.findById(id).orElseThrow(() -> new NotFoundException(ProductErrorCode.NOT_FOUND, id));
        return enrichWithInventory(product);
    }

    private ProductResult enrichWithInventory(ProductResult product) {
        if (!Boolean.TRUE.equals(product.inventoryTracking()) || product.inventoryId() == null) {
            return product;
        }
        InventorySnapshot snapshot = externalInventoryPort
                .getSnapshot(new InventoryQuery(product.comId(), product.id(), product.inventoryId()))
                .join();
        return product.withInventoryCount(snapshot.currentCount());
    }

    /**
     * Filters products from the relational store.
     *
     * @param query    filter query
     * @param pageable page request
     * @return paged product summaries
     * @throws BadRequestException when comId is not positive
     */
    @Transactional(readOnly = true)
    public Page<ProductSummaryResult> filterProducts(ProductFilterQuery query, Pageable pageable) {
        Guard.positive(query.comId(), () -> new BadRequestException(CommonErrorCode.INVALID_COMPANY));
        return productRepository.findByFilter(query, pageable);
    }

    /**
     * Full-text searches products from Elasticsearch.
     *
     * @param query    search query
     * @param pageable page request
     * @return paged product summaries
     * @throws BadRequestException when comId is not positive
     */
    @Transactional(readOnly = true)
    public Page<ProductSummaryResult> search(ProductSearchQuery query, Pageable pageable) {
        Guard.positive(query.comId(), () -> new BadRequestException(CommonErrorCode.INVALID_COMPANY));
        return productSearchRepository.search(query, pageable);
    }

    /**
     * Returns a lightweight projection for lookup use cases.
     *
     * @param comId company identifier
     * @return product lookup list
     * @throws BadRequestException when comId is not positive
     */
    @Transactional(readOnly = true)
    public List<ProductLightResult> findLightByComId(int comId) {
        Guard.positive(comId, () -> new BadRequestException(CommonErrorCode.INVALID_COMPANY));
        return productRepository.findLightByComId(comId);
    }

    @SuppressWarnings("checkstyle:ParameterNumber")
    private void validateProductFields(int comId, String code, String name, BigDecimal inPrice, BigDecimal outPrice) {
        Guard.positive(comId, () -> new BadRequestException(CommonErrorCode.INVALID_COMPANY));
        Guard.notBlank(code, () -> new BadRequestException(ProductErrorCode.INVALID_CODE));
        Guard.notBlank(name, () -> new BadRequestException(ProductErrorCode.INVALID_NAME));
        Guard.notNegativeIfPresent(inPrice, () -> new BadRequestException(ProductErrorCode.INVALID_IN_PRICE));
        Guard.notNegativeIfPresent(outPrice, () -> new BadRequestException(ProductErrorCode.INVALID_OUT_PRICE));
    }

    private void ensureCodeUnique(int comId, String code) {
        if (productRepository.existsByComIdAndCode(comId, code)) {
            throw new ConflictException(ProductErrorCode.CODE_DUPLICATE, code, comId);
        }
    }
}
