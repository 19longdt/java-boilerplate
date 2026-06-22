package com.company.boilerplate.application.group;

import java.util.List;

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
import com.company.boilerplate.domain.group.command.AssignProductsCommand;
import com.company.boilerplate.domain.group.command.CreateGroupCommand;
import com.company.boilerplate.domain.group.exception.GroupErrorCode;
import com.company.boilerplate.domain.group.model.ProductGroupResult;
import com.company.boilerplate.domain.group.repository.ProductGroupRepository;
import com.company.boilerplate.domain.group.repository.ProductProductGroupRepository;

/** Handles product group operations and product-group assignments. */
@Service
public class ProductGroupService {

    private final ProductGroupRepository productGroupRepository;
    private final ProductProductGroupRepository productProductGroupRepository;
    private final ProductRepository productRepository;

    /**
     * Creates the service with repository dependencies.
     *
     * @param productGroupRepository group repository
     * @param productProductGroupRepository group assignment repository
     * @param productRepository product repository
     */
    public ProductGroupService(
            ProductGroupRepository productGroupRepository,
            ProductProductGroupRepository productProductGroupRepository,
            ProductRepository productRepository) {
        this.productGroupRepository = productGroupRepository;
        this.productProductGroupRepository = productProductGroupRepository;
        this.productRepository = productRepository;
    }

    /**
     * Creates a group.
     *
     * @param command create-group command
     * @return created group
     * @throws BadRequestException when comId is invalid or parent belongs to a different company
     * @throws ConflictException when the group code already exists
     * @throws NotFoundException when the parent group does not exist
     */
    @Transactional
    public ProductGroupResult createGroup(CreateGroupCommand command) {
        Guard.positive(command.comId(), () -> new BadRequestException(CommonErrorCode.INVALID_COMPANY));
        if (productGroupRepository.existsByComIdAndCode(command.comId(), command.code())) {
            throw new ConflictException(GroupErrorCode.CODE_DUPLICATE);
        }
        if (command.parentId() != null) {
            ProductGroupResult parent = getExistingGroup(command.parentId().intValue());
            if (parent.comId() != command.comId()) {
                throw new BadRequestException(GroupErrorCode.PARENT_COMPANY_MISMATCH);
            }
        }
        return productGroupRepository.save(command);
    }

    /**
     * Returns a flat list of groups for tree building at the frontend.
     *
     * @param comId company identifier
     * @return groups
     * @throws BadRequestException when comId is not positive
     */
    @Transactional(readOnly = true)
    public List<ProductGroupResult> getGroupTree(int comId) {
        Guard.positive(comId, () -> new BadRequestException(CommonErrorCode.INVALID_COMPANY));
        return productGroupRepository.findByComId(comId);
    }

    /**
     * Assigns products to one group.
     *
     * @param command assign-products command
     * @throws BadRequestException when company ids do not match or product ids are duplicated
     * @throws NotFoundException when the group or any product is not found
     */
    @Transactional
    public void assignProducts(AssignProductsCommand command) {
        ProductGroupResult group = getExistingGroup(command.groupId());
        if (group.comId() != command.comId()) {
            throw new BadRequestException(GroupErrorCode.COMPANY_MISMATCH);
        }
        long distinctCount = command.productIds().stream().distinct().count();
        if (distinctCount != command.productIds().size()) {
            throw new BadRequestException(GroupErrorCode.PRODUCT_LIST_DUPLICATE);
        }
        List<ProductResult> products = productRepository.findByIds(command.productIds());
        if (products.size() != command.productIds().size()) {
            throw new NotFoundException(GroupErrorCode.PRODUCT_LIST_INVALID);
        }
        for (ProductResult product : products) {
            if (product.comId() != command.comId()) {
                throw new BadRequestException(GroupErrorCode.PRODUCT_COMPANY_MISMATCH);
            }
            if (!productProductGroupRepository.exists(product.id(), command.groupId())) {
                productProductGroupRepository.assign(product.id(), command.groupId(), command.creator());
            }
        }
    }

    /**
     * Unassigns one product from one group.
     *
     * @param productId product identifier
     * @param groupId group identifier
     */
    @Transactional
    public void unassignProduct(int productId, int groupId) {
        productProductGroupRepository.unassign(productId, groupId);
    }

    /**
     * Finds all groups assigned to a product.
     *
     * @param productId product identifier
     * @return assigned groups
     */
    @Transactional(readOnly = true)
    public List<ProductGroupResult> findGroupsByProduct(int productId) {
        getExistingProduct(productId);
        List<Integer> groupIds = productProductGroupRepository.findGroupIdsByProductId(productId);
        if (groupIds.isEmpty()) {
            return List.of();
        }
        return productGroupRepository.findByIds(groupIds);
    }

    /**
     * Deletes a group when it has no children or product links.
     *
     * @param groupId group identifier
     * @throws ConflictException when the group still has children or product links
     * @throws NotFoundException when the group does not exist
     */
    @Transactional
    public void deleteGroup(int groupId) {
        getExistingGroup(groupId);
        if (productGroupRepository.hasChildren(groupId)) {
            throw new ConflictException(GroupErrorCode.HAS_CHILDREN);
        }
        if (productGroupRepository.hasProductLinks(groupId)) {
            throw new ConflictException(GroupErrorCode.HAS_PRODUCT_LINKS);
        }
        productGroupRepository.delete(groupId);
    }

    private ProductGroupResult getExistingGroup(int groupId) {
        return productGroupRepository
                .findById(groupId)
                .orElseThrow(() -> new NotFoundException(GroupErrorCode.NOT_FOUND, groupId));
    }

    private ProductResult getExistingProduct(int productId) {
        return productRepository
                .findById(productId)
                .orElseThrow(() -> new NotFoundException(ProductErrorCode.NOT_FOUND, productId));
    }
}
