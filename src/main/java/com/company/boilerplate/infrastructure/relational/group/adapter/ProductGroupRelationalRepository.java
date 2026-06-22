package com.company.boilerplate.infrastructure.relational.group.adapter;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.company.boilerplate.domain.group.command.CreateGroupCommand;
import com.company.boilerplate.domain.group.model.ProductGroupResult;
import com.company.boilerplate.domain.group.repository.ProductGroupRepository;
import com.company.boilerplate.infrastructure.relational.group.entity.ProductGroupJpaEntity;
import com.company.boilerplate.infrastructure.relational.group.jpa.ProductGroupJpaRepository;
import com.company.boilerplate.infrastructure.relational.group.jpa.ProductProductGroupJpaRepository;

/** Relational implementation of {@link ProductGroupRepository}. */
@Repository
public class ProductGroupRelationalRepository implements ProductGroupRepository {

    private final ProductGroupJpaRepository jpaRepository;
    private final ProductProductGroupJpaRepository productProductGroupJpaRepository;
    private final ProductGroupJpaMapper mapper;

    /**
     * Creates the repository with required dependencies.
     *
     * @param jpaRepository JPA repository
     * @param productProductGroupJpaRepository product-group link repository
     * @param mapper group entity mapper
     */
    public ProductGroupRelationalRepository(
            ProductGroupJpaRepository jpaRepository,
            ProductProductGroupJpaRepository productProductGroupJpaRepository,
            ProductGroupJpaMapper mapper) {
        this.jpaRepository = jpaRepository;
        this.productProductGroupJpaRepository = productProductGroupJpaRepository;
        this.mapper = mapper;
    }

    @Override
    public Optional<ProductGroupResult> findById(int id) {
        return jpaRepository.findById(id).map(mapper::toResult);
    }

    @Override
    public boolean existsByComIdAndCode(int comId, String code) {
        return jpaRepository.existsByComIdAndCode(comId, code);
    }

    @Override
    public ProductGroupResult save(CreateGroupCommand command) {
        LocalDateTime now = LocalDateTime.now();
        ProductGroupJpaEntity entity = mapper.toNewEntity(command, now);
        return mapper.toResult(jpaRepository.save(entity));
    }

    @Override
    public List<ProductGroupResult> findByComId(int comId) {
        return jpaRepository.findByComId(comId).stream().map(mapper::toResult).toList();
    }

    @Override
    public List<ProductGroupResult> findByParentId(Long parentId) {
        return jpaRepository.findByParentId(parentId).stream()
                .map(mapper::toResult)
                .toList();
    }

    @Override
    public boolean hasChildren(int groupId) {
        return jpaRepository.existsByParentId((long) groupId);
    }

    @Override
    public boolean hasProductLinks(int groupId) {
        return !productProductGroupJpaRepository.findByProductGroupId(groupId).isEmpty();
    }

    @Override
    public List<ProductGroupResult> findByIds(Collection<Integer> ids) {
        return jpaRepository.findAllById(ids).stream().map(mapper::toResult).toList();
    }

    @Override
    public void delete(int groupId) {
        jpaRepository.deleteById(groupId);
    }
}
