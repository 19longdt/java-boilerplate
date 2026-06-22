package com.company.boilerplate.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.TestPropertySource;

import com.company.boilerplate.application.catalog.ProductCatalogService;
import com.company.boilerplate.domain.catalog.model.ProductResult;
import com.company.boilerplate.domain.catalog.repository.ProductRepository;
import com.company.boilerplate.infrastructure.tenant.TenantContext;

/** Verifies that the Redis cache is isolated per tenant. */
@TestPropertySource(properties = "app.cache.type=redis")
class CacheTenantIsolationIT extends BaseIT {

    @Autowired
    ProductCatalogService productCatalogService;

    @MockBean
    ProductRepository productRepository;

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    @Test
    void tenantA_andTenantB_getIndependentCacheEntries() {
        ProductResult product = new ProductResult(
                1,
                1,
                "P001",
                "Widget",
                "BOX",
                BigDecimal.ONE,
                BigDecimal.TEN,
                "BC1",
                "BC2",
                BigDecimal.ONE,
                5,
                BigDecimal.ZERO,
                "desc",
                true,
                7,
                8,
                LocalDateTime.now(),
                LocalDateTime.now(),
                "img",
                true);
        when(productRepository.findById(1)).thenReturn(Optional.of(product));

        TenantContext.set("mssql");
        ProductResult resultA = productCatalogService.getById(1);

        TenantContext.set("postgresql");
        ProductResult resultB = productCatalogService.getById(1);

        assertThat(resultA).isNotNull();
        assertThat(resultB).isNotNull();
        verify(productRepository, times(2)).findById(1);
    }
}
