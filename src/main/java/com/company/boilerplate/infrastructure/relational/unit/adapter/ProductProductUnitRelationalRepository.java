package com.company.boilerplate.infrastructure.relational.unit.adapter;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.company.boilerplate.domain.unit.command.SaveProductProductUnitCommand;
import com.company.boilerplate.domain.unit.model.ProductProductUnitResult;
import com.company.boilerplate.domain.unit.repository.ProductProductUnitRepository;
import com.company.boilerplate.infrastructure.relational.unit.entity.ProductProductUnitJpaEntity;
import com.company.boilerplate.infrastructure.relational.unit.jpa.ProductProductUnitJpaRepository;

/** Relational implementation of {@link ProductProductUnitRepository}. */
@Repository
public class ProductProductUnitRelationalRepository implements ProductProductUnitRepository {

    private final ProductProductUnitJpaRepository jpaRepository;
    private final ProductProductUnitJpaMapper mapper;

    /**
     * Creates the repository with required dependencies.
     *
     * @param jpaRepository JPA repository
     * @param mapper product-unit link mapper
     */
    public ProductProductUnitRelationalRepository(
            ProductProductUnitJpaRepository jpaRepository, ProductProductUnitJpaMapper mapper) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    public List<ProductProductUnitResult> findByProductId(int productId) {
        return jpaRepository.findByProductId(productId).stream()
                .map(mapper::toResult)
                .toList();
    }

    @Override
    public Optional<ProductProductUnitResult> findPrimaryByProductId(int productId) {
        return jpaRepository.findByProductIdAndIsPrimaryTrue(productId).map(mapper::toResult);
    }

    @Override
    public void saveAll(int productId, List<SaveProductProductUnitCommand> units) {
        LocalDateTime now = LocalDateTime.now();
        List<ProductProductUnitJpaEntity> entities = units.stream()
                .map(unit -> mapper.toNewEntity(productId, unit, now))
                .toList();
        jpaRepository.saveAll(entities);
    }

    @Override
    public void deleteByProductId(int productId) {
        jpaRepository.deleteByProductId(productId);
    }
}
