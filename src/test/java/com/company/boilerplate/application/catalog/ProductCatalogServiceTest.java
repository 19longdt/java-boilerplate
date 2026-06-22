package com.company.boilerplate.application.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.company.boilerplate.application.catalog.event.ProductCacheEvictEvent;
import com.company.boilerplate.application.port.client.ExternalInventoryPort;
import com.company.boilerplate.application.port.tenant.TenantResolver;
import com.company.boilerplate.domain.catalog.command.CreateProductCommand;
import com.company.boilerplate.domain.catalog.command.UpdateProductCommand;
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

@ExtendWith(MockitoExtension.class)
class ProductCatalogServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private ProductSearchRepository productSearchRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private TenantResolver tenantResolver;

    @Mock
    private ExternalInventoryPort externalInventoryPort;

    @Nested
    class CreateProductTests {

        @Test
        void createProductHappyPath() {
            ProductCatalogService service = new ProductCatalogService(
                    productRepository, productSearchRepository, eventPublisher, tenantResolver, externalInventoryPort);
            CreateProductCommand command = createCommand();
            when(productRepository.existsByComIdAndCode(1, "P001")).thenReturn(false);
            when(productRepository.save(command)).thenReturn(product(1, true));

            ProductResult result = service.createProduct(command);

            assertThat(result.id()).isEqualTo(1);
            verify(productRepository).save(command);
            verify(eventPublisher).publishEvent(any(ProductCacheEvictEvent.class));
        }

        @Test
        void createProductDuplicateCodeThrows409() {
            ProductCatalogService service = new ProductCatalogService(
                    productRepository, productSearchRepository, eventPublisher, tenantResolver, externalInventoryPort);
            when(productRepository.existsByComIdAndCode(1, "P001")).thenReturn(true);

            assertThatThrownBy(() -> service.createProduct(createCommand())).isInstanceOf(ConflictException.class);
        }

        @Test
        void createProductInvalidInPriceThrows400() {
            ProductCatalogService service = new ProductCatalogService(
                    productRepository, productSearchRepository, eventPublisher, tenantResolver, externalInventoryPort);
            CreateProductCommand command = new CreateProductCommand(
                    1,
                    "P001",
                    "Widget",
                    "BOX",
                    new BigDecimal("-1"),
                    BigDecimal.TEN,
                    "BC1",
                    null,
                    BigDecimal.ONE,
                    "desc",
                    true,
                    7,
                    "img",
                    true);

            assertThatThrownBy(() -> service.createProduct(command)).isInstanceOf(BadRequestException.class);
        }

        @Test
        void createProductInvalidComIdThrows400() {
            ProductCatalogService service = new ProductCatalogService(
                    productRepository, productSearchRepository, eventPublisher, tenantResolver, externalInventoryPort);

            assertThatThrownBy(() -> service.createProduct(new CreateProductCommand(
                            0,
                            "P001",
                            "Widget",
                            "BOX",
                            BigDecimal.ONE,
                            BigDecimal.TEN,
                            "BC1",
                            null,
                            BigDecimal.ONE,
                            "desc",
                            true,
                            7,
                            "img",
                            true)))
                    .isInstanceOf(BadRequestException.class);
        }

        @Test
        void createProductBlankCodeThrows400() {
            ProductCatalogService service = new ProductCatalogService(
                    productRepository, productSearchRepository, eventPublisher, tenantResolver, externalInventoryPort);

            assertThatThrownBy(() -> service.createProduct(new CreateProductCommand(
                            1,
                            "",
                            "Widget",
                            "BOX",
                            BigDecimal.ONE,
                            BigDecimal.TEN,
                            "BC1",
                            null,
                            BigDecimal.ONE,
                            "desc",
                            true,
                            7,
                            "img",
                            true)))
                    .isInstanceOf(BadRequestException.class);
        }

        @Test
        void createProductBlankNameThrows400() {
            ProductCatalogService service = new ProductCatalogService(
                    productRepository, productSearchRepository, eventPublisher, tenantResolver, externalInventoryPort);

            assertThatThrownBy(() -> service.createProduct(new CreateProductCommand(
                            1,
                            "P001",
                            "",
                            "BOX",
                            BigDecimal.ONE,
                            BigDecimal.TEN,
                            "BC1",
                            null,
                            BigDecimal.ONE,
                            "desc",
                            true,
                            7,
                            "img",
                            true)))
                    .isInstanceOf(BadRequestException.class);
        }

        @Test
        void createProductNegativeOutPriceThrows400() {
            ProductCatalogService service = new ProductCatalogService(
                    productRepository, productSearchRepository, eventPublisher, tenantResolver, externalInventoryPort);

            assertThatThrownBy(() -> service.createProduct(new CreateProductCommand(
                            1,
                            "P001",
                            "Widget",
                            "BOX",
                            BigDecimal.ONE,
                            new BigDecimal("-1"),
                            "BC1",
                            null,
                            BigDecimal.ONE,
                            "desc",
                            true,
                            7,
                            "img",
                            true)))
                    .isInstanceOf(BadRequestException.class);
        }
    }

    @Nested
    class UpdateProductTests {

        @Test
        void updateProductHappyPath() {
            ProductCatalogService service = new ProductCatalogService(
                    productRepository, productSearchRepository, eventPublisher, tenantResolver, externalInventoryPort);
            UpdateProductCommand command = new UpdateProductCommand(
                    1,
                    1,
                    "P001",
                    "Widget Updated",
                    "BOX",
                    BigDecimal.ONE,
                    new BigDecimal("2"),
                    "BC1",
                    "BC2",
                    BigDecimal.ONE,
                    "desc",
                    true,
                    8,
                    "img",
                    true);
            when(productRepository.findById(1)).thenReturn(Optional.of(product(1, true)));
            when(productRepository.update(command)).thenReturn(product(1, true));

            ProductResult result = service.updateProduct(command);

            assertThat(result.name()).isEqualTo("Widget");
            verify(productRepository).update(command);
            verify(eventPublisher).publishEvent(any(ProductCacheEvictEvent.class));
        }

        @Test
        void updateProductNotFoundThrows404() {
            ProductCatalogService service = new ProductCatalogService(
                    productRepository, productSearchRepository, eventPublisher, tenantResolver, externalInventoryPort);
            when(productRepository.findById(1)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.updateProduct(new UpdateProductCommand(
                            1,
                            1,
                            "P001",
                            "Widget",
                            "BOX",
                            BigDecimal.ONE,
                            BigDecimal.TEN,
                            "BC1",
                            null,
                            BigDecimal.ONE,
                            "desc",
                            true,
                            8,
                            "img",
                            true)))
                    .isInstanceOf(NotFoundException.class);
        }

        @Test
        void updateActiveNotFoundThrows404() {
            ProductCatalogService service = new ProductCatalogService(
                    productRepository, productSearchRepository, eventPublisher, tenantResolver, externalInventoryPort);
            when(productRepository.findById(9)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.updateActive(9, false)).isInstanceOf(NotFoundException.class);
        }

        @Test
        void updateProductCompanyMismatchThrows400() {
            ProductCatalogService service = new ProductCatalogService(
                    productRepository, productSearchRepository, eventPublisher, tenantResolver, externalInventoryPort);
            when(productRepository.findById(1)).thenReturn(Optional.of(product(1, true)));

            assertThatThrownBy(() -> service.updateProduct(new UpdateProductCommand(
                            1,
                            99,
                            "P001",
                            "Widget",
                            "BOX",
                            BigDecimal.ONE,
                            BigDecimal.TEN,
                            "BC1",
                            null,
                            BigDecimal.ONE,
                            "desc",
                            true,
                            8,
                            "img",
                            true)))
                    .isInstanceOf(BadRequestException.class);
        }

        @Test
        void updateProductChangedCodeDuplicateThrows409() {
            ProductCatalogService service = new ProductCatalogService(
                    productRepository, productSearchRepository, eventPublisher, tenantResolver, externalInventoryPort);
            when(productRepository.findById(1)).thenReturn(Optional.of(product(1, true)));
            when(productRepository.existsByComIdAndCode(1, "P002")).thenReturn(true);

            assertThatThrownBy(() -> service.updateProduct(new UpdateProductCommand(
                            1,
                            1,
                            "P002",
                            "Widget",
                            "BOX",
                            BigDecimal.ONE,
                            BigDecimal.TEN,
                            "BC1",
                            null,
                            BigDecimal.ONE,
                            "desc",
                            true,
                            8,
                            "img",
                            true)))
                    .isInstanceOf(ConflictException.class);
        }
    }

    @Nested
    class ReadTests {

        @Test
        void filterProductsDelegatesToRepository() {
            ProductCatalogService service = new ProductCatalogService(
                    productRepository, productSearchRepository, eventPublisher, tenantResolver, externalInventoryPort);
            ProductFilterQuery query = new ProductFilterQuery(1, true, "P001");
            when(productRepository.findByFilter(query, Pageable.unpaged()))
                    .thenReturn(new PageImpl<>(List.of(summary(1, true))));

            var page = service.filterProducts(query, Pageable.unpaged());

            assertThat(page.getContent()).hasSize(1);
        }

        @Test
        void searchDelegatesToSearchRepository() {
            ProductCatalogService service = new ProductCatalogService(
                    productRepository, productSearchRepository, eventPublisher, tenantResolver, externalInventoryPort);
            ProductSearchQuery query = new ProductSearchQuery(1, "widget", true);
            when(productSearchRepository.search(query, Pageable.unpaged()))
                    .thenReturn(new PageImpl<>(List.of(summary(1, true))));

            var page = service.search(query, Pageable.unpaged());

            assertThat(page.getContent()).hasSize(1);
        }

        @Test
        void findLightByComIdDelegatesToRepository() {
            ProductCatalogService service = new ProductCatalogService(
                    productRepository, productSearchRepository, eventPublisher, tenantResolver, externalInventoryPort);
            when(productRepository.findLightByComId(1))
                    .thenReturn(List.of(new ProductLightResult(1, "P001", "Widget", BigDecimal.ONE, BigDecimal.TEN)));

            List<ProductLightResult> results = service.findLightByComId(1);

            assertThat(results).hasSize(1);
            assertThat(results.get(0).outPrice()).isEqualByComparingTo("10");
        }
    }

    private CreateProductCommand createCommand() {
        return new CreateProductCommand(
                1,
                "P001",
                "Widget",
                "BOX",
                BigDecimal.ONE,
                BigDecimal.TEN,
                "BC1",
                "BC2",
                BigDecimal.ONE,
                "desc",
                true,
                7,
                "img",
                true);
    }

    private ProductResult product(int id, boolean active) {
        return new ProductResult(
                id,
                1,
                "P001",
                "Widget",
                "BOX",
                BigDecimal.ONE,
                BigDecimal.TEN,
                "BC1",
                "BC2",
                BigDecimal.ONE,
                null,
                BigDecimal.ZERO,
                "desc",
                active,
                7,
                8,
                LocalDateTime.now(),
                LocalDateTime.now(),
                "img",
                false);
    }

    private ProductSummaryResult summary(int id, boolean active) {
        return new ProductSummaryResult(id, 1, "P001", "Widget", BigDecimal.ONE, BigDecimal.TEN, active);
    }
}
