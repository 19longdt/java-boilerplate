package com.company.boilerplate.application.group;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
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
import com.company.boilerplate.domain.exception.NotFoundException;
import com.company.boilerplate.domain.group.command.AssignProductsCommand;
import com.company.boilerplate.domain.group.command.CreateGroupCommand;
import com.company.boilerplate.domain.group.model.ProductGroupResult;
import com.company.boilerplate.domain.group.repository.ProductGroupRepository;
import com.company.boilerplate.domain.group.repository.ProductProductGroupRepository;

@ExtendWith(MockitoExtension.class)
class ProductGroupServiceTest {

    @Mock
    private ProductGroupRepository productGroupRepository;

    @Mock
    private ProductProductGroupRepository productProductGroupRepository;

    @Mock
    private ProductRepository productRepository;

    @Nested
    class GroupIntegrityTests {

        @Test
        void createGroupParentNotFoundThrows404() {
            ProductGroupService service =
                    new ProductGroupService(productGroupRepository, productProductGroupRepository, productRepository);
            when(productGroupRepository.existsByComIdAndCode(1, "CHILD")).thenReturn(false);
            when(productGroupRepository.findById(10)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.createGroup(new CreateGroupCommand(1, "CHILD", "Child", null, 10L, 7)))
                    .isInstanceOf(NotFoundException.class);
        }

        @Test
        void createGroupParentCrossComIdThrows400() {
            ProductGroupService service =
                    new ProductGroupService(productGroupRepository, productProductGroupRepository, productRepository);
            when(productGroupRepository.existsByComIdAndCode(1, "CHILD")).thenReturn(false);
            when(productGroupRepository.findById(10)).thenReturn(Optional.of(group(10, 2)));

            assertThatThrownBy(() -> service.createGroup(new CreateGroupCommand(1, "CHILD", "Child", null, 10L, 7)))
                    .isInstanceOf(BadRequestException.class);
        }

        @Test
        void createGroupDuplicateCodeThrows409() {
            ProductGroupService service =
                    new ProductGroupService(productGroupRepository, productProductGroupRepository, productRepository);
            when(productGroupRepository.existsByComIdAndCode(1, "ROOT")).thenReturn(true);

            assertThatThrownBy(() -> service.createGroup(new CreateGroupCommand(1, "ROOT", "Root", null, null, 7)))
                    .isInstanceOf(ConflictException.class);
        }

        @Test
        void deleteGroupHasChildrenThrows409() {
            ProductGroupService service =
                    new ProductGroupService(productGroupRepository, productProductGroupRepository, productRepository);
            when(productGroupRepository.findById(10)).thenReturn(Optional.of(group(10, 1)));
            when(productGroupRepository.hasChildren(10)).thenReturn(true);

            assertThatThrownBy(() -> service.deleteGroup(10)).isInstanceOf(ConflictException.class);
        }

        @Test
        void deleteGroupHasProductLinksThrows409() {
            ProductGroupService service =
                    new ProductGroupService(productGroupRepository, productProductGroupRepository, productRepository);
            when(productGroupRepository.findById(10)).thenReturn(Optional.of(group(10, 1)));
            when(productGroupRepository.hasChildren(10)).thenReturn(false);
            when(productGroupRepository.hasProductLinks(10)).thenReturn(true);

            assertThatThrownBy(() -> service.deleteGroup(10)).isInstanceOf(ConflictException.class);
        }

        @Test
        void createGroupInvalidComIdThrows400() {
            ProductGroupService service =
                    new ProductGroupService(productGroupRepository, productProductGroupRepository, productRepository);

            assertThatThrownBy(() -> service.createGroup(new CreateGroupCommand(0, "ROOT", "Root", null, null, 7)))
                    .isInstanceOf(BadRequestException.class);
        }

        @Test
        void deleteGroupHappyPath() {
            ProductGroupService service =
                    new ProductGroupService(productGroupRepository, productProductGroupRepository, productRepository);
            when(productGroupRepository.findById(10)).thenReturn(Optional.of(group(10, 1)));
            when(productGroupRepository.hasChildren(10)).thenReturn(false);
            when(productGroupRepository.hasProductLinks(10)).thenReturn(false);

            service.deleteGroup(10);

            verify(productGroupRepository).delete(10);
        }
    }

    @Nested
    class AssignmentTests {

        @Test
        void assignProductsHappyPath() {
            ProductGroupService service =
                    new ProductGroupService(productGroupRepository, productProductGroupRepository, productRepository);
            when(productGroupRepository.findById(10)).thenReturn(Optional.of(group(10, 1)));
            when(productRepository.findByIds(List.of(1, 2))).thenReturn(List.of(product(1, 1), product(2, 1)));
            when(productProductGroupRepository.exists(1, 10)).thenReturn(false);
            when(productProductGroupRepository.exists(2, 10)).thenReturn(false);

            service.assignProducts(new AssignProductsCommand(1, 10, List.of(1, 2), 7));

            verify(productProductGroupRepository).assign(1, 10, 7);
            verify(productProductGroupRepository).assign(2, 10, 7);
        }

        @Test
        void assignProductsMissingProductThrows404() {
            ProductGroupService service =
                    new ProductGroupService(productGroupRepository, productProductGroupRepository, productRepository);
            when(productGroupRepository.findById(10)).thenReturn(Optional.of(group(10, 1)));
            when(productRepository.findByIds(List.of(1, 2))).thenReturn(List.of(product(1, 1)));

            assertThatThrownBy(() -> service.assignProducts(new AssignProductsCommand(1, 10, List.of(1, 2), 7)))
                    .isInstanceOf(NotFoundException.class);
        }

        @Test
        void assignProductsSkipsExistingLink() {
            ProductGroupService service =
                    new ProductGroupService(productGroupRepository, productProductGroupRepository, productRepository);
            when(productGroupRepository.findById(10)).thenReturn(Optional.of(group(10, 1)));
            when(productRepository.findByIds(List.of(1))).thenReturn(List.of(product(1, 1)));
            when(productProductGroupRepository.exists(1, 10)).thenReturn(true);

            service.assignProducts(new AssignProductsCommand(1, 10, List.of(1), 7));

            verify(productProductGroupRepository, never()).assign(1, 10, 7);
        }

        @Test
        void findGroupsByProductReturnsAssignedGroups() {
            ProductGroupService service =
                    new ProductGroupService(productGroupRepository, productProductGroupRepository, productRepository);
            when(productRepository.findById(1)).thenReturn(Optional.of(product(1, 1)));
            when(productProductGroupRepository.findGroupIdsByProductId(1)).thenReturn(List.of(10));
            when(productGroupRepository.findByIds(List.of(10))).thenReturn(List.of(group(10, 1)));

            List<ProductGroupResult> results = service.findGroupsByProduct(1);

            assertThat(results).extracting(ProductGroupResult::id).containsExactly(10);
        }

        @Test
        void findGroupsByProductReturnsEmptyWhenNoGroups() {
            ProductGroupService service =
                    new ProductGroupService(productGroupRepository, productProductGroupRepository, productRepository);
            when(productRepository.findById(1)).thenReturn(Optional.of(product(1, 1)));
            when(productProductGroupRepository.findGroupIdsByProductId(1)).thenReturn(List.of());

            List<ProductGroupResult> results = service.findGroupsByProduct(1);

            assertThat(results).isEmpty();
        }

        @Test
        void assignProductsGroupCompanyMismatchThrows400() {
            ProductGroupService service =
                    new ProductGroupService(productGroupRepository, productProductGroupRepository, productRepository);
            when(productGroupRepository.findById(10)).thenReturn(Optional.of(group(10, 2)));

            assertThatThrownBy(() -> service.assignProducts(new AssignProductsCommand(1, 10, List.of(1), 7)))
                    .isInstanceOf(BadRequestException.class);
        }

        @Test
        void assignProductsDuplicateIdsThrows400() {
            ProductGroupService service =
                    new ProductGroupService(productGroupRepository, productProductGroupRepository, productRepository);
            when(productGroupRepository.findById(10)).thenReturn(Optional.of(group(10, 1)));

            assertThatThrownBy(() -> service.assignProducts(new AssignProductsCommand(1, 10, List.of(1, 1), 7)))
                    .isInstanceOf(BadRequestException.class);
        }

        @Test
        void assignProductsProductCompanyMismatchThrows400() {
            ProductGroupService service =
                    new ProductGroupService(productGroupRepository, productProductGroupRepository, productRepository);
            when(productGroupRepository.findById(10)).thenReturn(Optional.of(group(10, 1)));
            when(productRepository.findByIds(List.of(1))).thenReturn(List.of(product(1, 99)));

            assertThatThrownBy(() -> service.assignProducts(new AssignProductsCommand(1, 10, List.of(1), 7)))
                    .isInstanceOf(BadRequestException.class);
        }

        @Test
        void unassignProductDelegates() {
            ProductGroupService service =
                    new ProductGroupService(productGroupRepository, productProductGroupRepository, productRepository);

            service.unassignProduct(1, 10);

            verify(productProductGroupRepository).unassign(1, 10);
        }
    }

    private ProductGroupResult group(int id, int comId) {
        return new ProductGroupResult(
                id, comId, "Group", "GRP", "desc", 7, 8, LocalDateTime.now(), LocalDateTime.now(), "GROUP", null);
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
}
