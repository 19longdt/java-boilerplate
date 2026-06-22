package com.company.boilerplate.infrastructure.relational.unit.adapter;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.company.boilerplate.domain.unit.command.SaveProductUnitCommand;
import com.company.boilerplate.domain.unit.model.ProductUnitResult;
import com.company.boilerplate.domain.unit.repository.ProductUnitRepository;
import com.company.boilerplate.infrastructure.relational.unit.entity.ProductUnitJpaEntity;
import com.company.boilerplate.infrastructure.relational.unit.jpa.ProductUnitJpaRepository;

/** Relational implementation of {@link ProductUnitRepository}. */
@Repository
public class ProductUnitRelationalRepository implements ProductUnitRepository {

    private final ProductUnitJpaRepository jpaRepository;
    private final ProductUnitJpaMapper mapper;

    /**
     * Creates the repository with required dependencies.
     *
     * @param jpaRepository JPA repository
     * @param mapper unit entity mapper
     */
    public ProductUnitRelationalRepository(ProductUnitJpaRepository jpaRepository, ProductUnitJpaMapper mapper) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    public Optional<ProductUnitResult> findById(int id) {
        return jpaRepository.findById(id).map(mapper::toResult);
    }

    @Override
    public List<ProductUnitResult> findByComId(int comId) {
        return jpaRepository.findByComId(comId).stream().map(mapper::toResult).toList();
    }

    @Override
    public boolean existsByComIdAndName(int comId, String name) {
        return jpaRepository.existsByComIdAndName(comId, name);
    }

    @Override
    public ProductUnitResult save(SaveProductUnitCommand command) {
        LocalDateTime now = LocalDateTime.now();
        ProductUnitJpaEntity entity = mapper.toNewEntity(command, now);
        return mapper.toResult(jpaRepository.save(entity));
    }
}
