package com.company.boilerplate.infrastructure.relational.group.adapter;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Repository;

import com.company.boilerplate.domain.group.repository.ProductProductGroupRepository;
import com.company.boilerplate.infrastructure.relational.group.entity.ProductProductGroupJpaEntity;
import com.company.boilerplate.infrastructure.relational.group.jpa.ProductProductGroupJpaRepository;

/** Relational implementation of {@link ProductProductGroupRepository}. */
@Repository
public class ProductProductGroupRelationalRepository implements ProductProductGroupRepository {

    private final ProductProductGroupJpaRepository jpaRepository;
    private final ProductProductGroupJpaMapper mapper;

    /**
     * Creates the repository with required dependencies.
     *
     * @param jpaRepository JPA repository
     * @param mapper product-group link mapper
     */
    public ProductProductGroupRelationalRepository(
            ProductProductGroupJpaRepository jpaRepository, ProductProductGroupJpaMapper mapper) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    public void assign(int productId, int groupId, int creator) {
        LocalDateTime now = LocalDateTime.now();
        ProductProductGroupJpaEntity entity = mapper.toNewEntity(productId, groupId, creator, now);
        jpaRepository.save(entity);
    }

    @Override
    public void unassign(int productId, int groupId) {
        jpaRepository.deleteByProductIdAndProductGroupId(productId, groupId);
    }

    @Override
    public List<Integer> findGroupIdsByProductId(int productId) {
        return jpaRepository.findByProductId(productId).stream()
                .map(ProductProductGroupJpaEntity::getProductGroupId)
                .toList();
    }

    @Override
    public List<Integer> findProductIdsByGroupId(int groupId) {
        return jpaRepository.findByProductGroupId(groupId).stream()
                .map(ProductProductGroupJpaEntity::getProductId)
                .toList();
    }

    @Override
    public boolean exists(int productId, int groupId) {
        return jpaRepository.existsByProductIdAndProductGroupId(productId, groupId);
    }
}
