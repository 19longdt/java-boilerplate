package com.company.boilerplate.infrastructure.relational.catalog.adapter;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import com.company.boilerplate.domain.catalog.command.CreateProductCommand;
import com.company.boilerplate.domain.catalog.command.UpdateProductCommand;
import com.company.boilerplate.domain.catalog.model.ProductLightResult;
import com.company.boilerplate.domain.catalog.model.ProductResult;
import com.company.boilerplate.domain.catalog.model.ProductSummaryResult;
import com.company.boilerplate.domain.catalog.query.ProductFilterQuery;
import com.company.boilerplate.domain.catalog.repository.ProductRepository;
import com.company.boilerplate.infrastructure.relational.catalog.entity.ProductJpaEntity;
import com.company.boilerplate.infrastructure.relational.catalog.jpa.ProductJpaRepository;

/** Relational implementation of {@link ProductRepository}. */
@Repository
public class ProductRelationalRepository implements ProductRepository {

    private final ProductJpaRepository jpaRepository;
    private final ProductJpaMapper mapper;

    /**
     * Creates the repository with required dependencies.
     *
     * @param jpaRepository JPA repository (includes custom query fragment)
     * @param mapper product entity mapper
     */
    public ProductRelationalRepository(ProductJpaRepository jpaRepository, ProductJpaMapper mapper) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    public Optional<ProductResult> findById(int id) {
        return jpaRepository.findById(id).map(mapper::toResult);
    }

    @Override
    public boolean existsByComIdAndCode(int comId, String code) {
        return jpaRepository.existsByComIdAndCode(comId, code);
    }

    @Override
    // CPD-OFF: save and update set the same 13 shared product fields; they differ in creator/updater
    public ProductResult save(CreateProductCommand command) {
        ProductJpaEntity entity = mapper.toNewEntity(command, LocalDateTime.now());
        return mapper.toResult(jpaRepository.save(entity));
    }

    @Override
    public ProductResult update(UpdateProductCommand command) {
        ProductJpaEntity entity = jpaRepository.findById(command.id()).orElseThrow();
        mapper.applyUpdate(entity, command, LocalDateTime.now());
        return mapper.toResult(jpaRepository.save(entity));
    }

    // CPD-ON

    @Override
    public void updateActive(int id, boolean active) {
        ProductJpaEntity entity = jpaRepository.findById(id).orElseThrow();
        entity.setActive(active);
        entity.setUpdateTime(LocalDateTime.now());
        jpaRepository.save(entity);
    }

    @Override
    public Page<ProductSummaryResult> findByFilter(ProductFilterQuery query, Pageable pageable) {
        return jpaRepository.findByFilter(query, pageable);
    }

    @Override
    public List<ProductLightResult> findLightByComId(int comId) {
        return jpaRepository.findLightByComId(comId);
    }

    @Override
    public List<ProductResult> findByIds(Collection<Integer> ids) {
        return jpaRepository.findAllById(ids).stream().map(mapper::toResult).toList();
    }
}
