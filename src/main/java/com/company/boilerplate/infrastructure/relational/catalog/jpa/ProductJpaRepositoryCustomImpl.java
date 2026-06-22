package com.company.boilerplate.infrastructure.relational.catalog.jpa;

import java.math.BigDecimal;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.TypedQuery;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.company.boilerplate.domain.catalog.model.ProductLightResult;
import com.company.boilerplate.domain.catalog.model.ProductSummaryResult;
import com.company.boilerplate.domain.catalog.query.ProductFilterQuery;

/**
 * EntityManager-backed implementation of {@link ProductJpaRepositoryCustom}.
 */
public class ProductJpaRepositoryCustomImpl implements ProductJpaRepositoryCustom {

    private static final String FILTER_FROM = " FROM ProductJpaEntity p WHERE p.comId = :comId";

    private final EntityManager entityManager;

    /**
     * Creates the custom fragment with an entity manager.
     *
     * @param entityManager JPA entity manager
     */
    public ProductJpaRepositoryCustomImpl(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /**
     * Fetches only the 7 columns needed for {@link ProductSummaryResult} — no full entity hydration.
     * Alias-based Tuple access is robust against column-order changes and scales naturally when
     * additional JOINs are added (new aliases simply extend the SELECT clause).
     */
    @Override
    public Page<ProductSummaryResult> findByFilter(ProductFilterQuery query, Pageable pageable) {
        String dataJpql = buildSelectJpql(
                "SELECT p.id       AS id,"
                        + "     p.comId    AS comId,"
                        + "     p.code     AS code,"
                        + "     p.name     AS name,"
                        + "     p.inPrice  AS inPrice,"
                        + "     p.outPrice AS outPrice,"
                        + "     p.active   AS active",
                query,
                "ORDER BY p.updateTime DESC, p.id DESC");

        TypedQuery<Tuple> dataQuery = entityManager.createQuery(dataJpql, Tuple.class);
        bindFilterParameters(query, dataQuery);
        dataQuery.setFirstResult((int) pageable.getOffset());
        dataQuery.setMaxResults(pageable.getPageSize());

        List<ProductSummaryResult> items = dataQuery.getResultList().stream()
                .map(t -> new ProductSummaryResult(
                        t.get("id", Integer.class),
                        t.get("comId", Integer.class),
                        t.get("code", String.class),
                        t.get("name", String.class),
                        t.get("inPrice", BigDecimal.class),
                        t.get("outPrice", BigDecimal.class),
                        t.get("active", Boolean.class)))
                .toList();

        TypedQuery<Long> countQuery =
                entityManager.createQuery(buildSelectJpql("SELECT COUNT(p)", query, null), Long.class);
        bindFilterParameters(query, countQuery);

        return new PageImpl<>(items, pageable, countQuery.getSingleResult());
    }

    /**
     * Fetches only the 5 columns needed for {@link ProductLightResult}.
     * Same Tuple pattern — adding a JOIN for unit name in the future is a one-line SELECT extension.
     */
    @Override
    public List<ProductLightResult> findLightByComId(int comId) {
        return entityManager
                .createQuery(
                        "SELECT p.id       AS id,"
                                + "     p.code     AS code,"
                                + "     p.name     AS name,"
                                + "     p.inPrice  AS inPrice,"
                                + "     p.outPrice AS outPrice"
                                + " FROM ProductJpaEntity p"
                                + " WHERE p.comId = :comId"
                                + " ORDER BY p.name",
                        Tuple.class)
                .setParameter("comId", comId)
                .getResultList()
                .stream()
                .map(t -> new ProductLightResult(
                        t.get("id", Integer.class),
                        t.get("code", String.class),
                        t.get("name", String.class),
                        t.get("inPrice", BigDecimal.class),
                        t.get("outPrice", BigDecimal.class)))
                .toList();
    }

    /**
     * Builds a JPQL statement by composing a SELECT clause, shared FROM + WHERE predicates,
     * and an optional ORDER BY. Adding a JOIN in the future only requires extending this method.
     *
     * @param select the SELECT clause fragment
     * @param query filter criteria used to append optional WHERE conditions
     * @param orderBy optional ORDER BY clause; pass {@code null} to omit
     * @return the complete JPQL string
     */
    private String buildSelectJpql(String select, ProductFilterQuery query, String orderBy) {
        StringBuilder jpql = new StringBuilder(select).append(FILTER_FROM);
        if (query.active() != null) {
            jpql.append(" AND p.active = :active");
        }
        if (query.code() != null && !query.code().isBlank()) {
            jpql.append(" AND p.code = :code");
        }
        if (orderBy != null) {
            jpql.append(' ').append(orderBy);
        }
        return jpql.toString();
    }

    private void bindFilterParameters(ProductFilterQuery query, TypedQuery<?> typedQuery) {
        typedQuery.setParameter("comId", query.comId());
        if (query.active() != null) {
            typedQuery.setParameter("active", query.active());
        }
        if (query.code() != null && !query.code().isBlank()) {
            typedQuery.setParameter("code", query.code());
        }
    }
}
