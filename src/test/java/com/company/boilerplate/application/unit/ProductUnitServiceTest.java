package com.company.boilerplate.application.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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

import com.company.boilerplate.domain.catalog.model.ProductResult;
import com.company.boilerplate.domain.catalog.repository.ProductRepository;
import com.company.boilerplate.domain.exception.BadRequestException;
import com.company.boilerplate.domain.exception.ConflictException;
import com.company.boilerplate.domain.unit.command.SaveProductProductUnitCommand;
import com.company.boilerplate.domain.unit.command.SaveProductUnitCommand;
import com.company.boilerplate.domain.unit.model.ProductProductUnitResult;
import com.company.boilerplate.domain.unit.model.ProductUnitResult;
import com.company.boilerplate.domain.unit.repository.ProductProductUnitRepository;
import com.company.boilerplate.domain.unit.repository.ProductUnitRepository;

@ExtendWith(MockitoExtension.class)
class ProductUnitServiceTest {

    @Mock
    private ProductUnitRepository productUnitRepository;

    @Mock
    private ProductProductUnitRepository productProductUnitRepository;

    @Mock
    private ProductRepository productRepository;

    @Nested
    class CreateUnitTests {

        @Test
        void createUnitSuccess() {
            ProductUnitService service =
                    new ProductUnitService(productUnitRepository, productProductUnitRepository, productRepository);
            SaveProductUnitCommand command = new SaveProductUnitCommand(1, "Box", "desc", 9, true, 7);
            when(productUnitRepository.existsByComIdAndName(1, "Box")).thenReturn(false);
            when(productUnitRepository.save(command)).thenReturn(unit(1, 1));

            ProductUnitResult result = service.createUnit(command);

            assertThat(result.id()).isEqualTo(1);
        }

        @Test
        void createUnitDuplicateNameThrows409() {
            ProductUnitService service =
                    new ProductUnitService(productUnitRepository, productProductUnitRepository, productRepository);
            when(productUnitRepository.existsByComIdAndName(1, "Box")).thenReturn(true);

            assertThatThrownBy(() -> service.createUnit(new SaveProductUnitCommand(1, "Box", "desc", 9, true, 7)))
                    .isInstanceOf(ConflictException.class);
        }

        @Test
        void createUnitInvalidComIdThrows400() {
            ProductUnitService service =
                    new ProductUnitService(productUnitRepository, productProductUnitRepository, productRepository);

            assertThatThrownBy(() -> service.createUnit(new SaveProductUnitCommand(0, "Box", "desc", 9, true, 7)))
                    .isInstanceOf(BadRequestException.class);
        }
    }

    @Nested
    class ProductUnitLinkTests {

        @Test
        void savePrimaryUnitSuccess() {
            ProductUnitService service =
                    new ProductUnitService(productUnitRepository, productProductUnitRepository, productRepository);
            when(productRepository.findById(1)).thenReturn(Optional.of(product(1, 1)));
            when(productUnitRepository.findById(10)).thenReturn(Optional.of(unit(10, 1)));
            when(productProductUnitRepository.findByProductId(1)).thenReturn(List.of(link(1, 10, true)));

            List<ProductProductUnitResult> result = service.saveProductUnits(1, List.of(linkCommand(1, 1, 10, true)));

            assertThat(result).hasSize(1);
            verify(productProductUnitRepository).deleteByProductId(1);
            verify(productProductUnitRepository).saveAll(1, List.of(linkCommand(1, 1, 10, true)));
        }

        @Test
        void replaceUnitsRequiresExactlyOnePrimary() {
            ProductUnitService service =
                    new ProductUnitService(productUnitRepository, productProductUnitRepository, productRepository);
            when(productRepository.findById(1)).thenReturn(Optional.of(product(1, 1)));

            assertThatThrownBy(() -> service.saveProductUnits(
                            1, List.of(linkCommand(1, 1, 10, true), linkCommand(1, 1, 11, true))))
                    .isInstanceOf(BadRequestException.class);
        }

        @Test
        void getPrimaryDelegatesToRepository() {
            ProductUnitService service =
                    new ProductUnitService(productUnitRepository, productProductUnitRepository, productRepository);
            when(productRepository.findById(1)).thenReturn(Optional.of(product(1, 1)));
            when(productProductUnitRepository.findPrimaryByProductId(1)).thenReturn(Optional.of(link(1, 10, true)));

            Optional<ProductProductUnitResult> result = service.getPrimaryUnit(1);

            assertThat(result).isPresent();
            assertThat(result.get().isPrimary()).isTrue();
        }

        @Test
        void crossComIdAssignmentThrows400() {
            ProductUnitService service =
                    new ProductUnitService(productUnitRepository, productProductUnitRepository, productRepository);
            when(productRepository.findById(1)).thenReturn(Optional.of(product(1, 1)));
            when(productUnitRepository.findById(10)).thenReturn(Optional.of(unit(10, 2)));

            assertThatThrownBy(() -> service.saveProductUnits(1, List.of(linkCommand(1, 1, 10, true))))
                    .isInstanceOf(BadRequestException.class);
        }
    }

    private ProductUnitResult unit(int id, int comId) {
        return new ProductUnitResult(id, comId, "Box", "desc", 9, true, LocalDateTime.now(), 8, LocalDateTime.now(), 7);
    }

    private ProductResult product(int id, int comId) {
        return new ProductResult(
                id,
                comId,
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
    }

    private SaveProductProductUnitCommand linkCommand(int comId, int productId, int unitId, boolean primary) {
        return new SaveProductProductUnitCommand(
                comId,
                productId,
                unitId,
                "Box",
                primary,
                BigDecimal.ONE,
                false,
                BigDecimal.ONE,
                BigDecimal.TEN,
                true,
                "desc",
                BigDecimal.ZERO,
                "BOX",
                "BC1",
                "Widget",
                "WIDGET",
                7,
                8);
    }

    private ProductProductUnitResult link(int productId, int unitId, boolean primary) {
        return new ProductProductUnitResult(
                1,
                1,
                productId,
                unitId,
                "Box",
                primary,
                BigDecimal.ONE,
                false,
                BigDecimal.ONE,
                BigDecimal.TEN,
                true,
                "desc",
                BigDecimal.ZERO,
                "BOX",
                "BC1",
                "Widget",
                "WIDGET",
                7,
                8,
                LocalDateTime.now(),
                LocalDateTime.now());
    }
}
