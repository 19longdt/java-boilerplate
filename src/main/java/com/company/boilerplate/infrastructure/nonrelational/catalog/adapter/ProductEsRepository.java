package com.company.boilerplate.infrastructure.nonrelational.catalog.adapter;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import com.company.boilerplate.common.exception.SystemErrorCode;
import com.company.boilerplate.domain.catalog.model.ProductSummaryResult;
import com.company.boilerplate.domain.catalog.query.ProductSearchQuery;
import com.company.boilerplate.domain.catalog.repository.ProductSearchRepository;
import com.company.boilerplate.domain.exception.SystemException;
import com.company.boilerplate.infrastructure.nonrelational.catalog.document.ProductDocument;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;

/** Elasticsearch implementation of {@link ProductSearchRepository}. */
@Repository
public class ProductEsRepository implements ProductSearchRepository {

    private static final Logger LOG = LoggerFactory.getLogger(ProductEsRepository.class);

    private final ElasticsearchClient esClient;

    /**
     * Creates the repository with an Elasticsearch client.
     *
     * @param esClient Elasticsearch client
     */
    public ProductEsRepository(ElasticsearchClient esClient) {
        this.esClient = esClient;
    }

    @Override
    public Page<ProductSummaryResult> search(ProductSearchQuery query, Pageable pageable) {
        try {
            SearchRequest request = SearchRequest.of(r -> r.index("product")
                    .query(q -> q.bool(buildBoolQuery(query)))
                    .from((int) pageable.getOffset())
                    .size(pageable.getPageSize()));
            SearchResponse<ProductDocument> response = esClient.search(request, ProductDocument.class);
            List<ProductSummaryResult> results = toResults(response);
            long total =
                    response.hits().total() != null ? response.hits().total().value() : results.size();
            return new PageImpl<>(results, pageable, total);
        } catch (IOException e) {
            LOG.error("Elasticsearch search failed", e);
            throw new SystemException(SystemErrorCode.ES_SEARCH_FAILED, e);
        }
    }

    private BoolQuery buildBoolQuery(ProductSearchQuery query) {
        BoolQuery.Builder boolQuery = new BoolQuery.Builder();
        boolQuery.filter(f -> f.term(t -> t.field("com_id").value(query.comId())));
        if (query.active() != null) {
            boolQuery.filter(f -> f.term(t -> t.field("active").value(query.active())));
        }
        if (query.keyword() != null && !query.keyword().isBlank()) {
            boolQuery.must(m -> m.multiMatch(mm ->
                    mm.fields("name", "code", "unit", "bar_code", "bar_code_2").query(query.keyword())));
        }
        return boolQuery.build();
    }

    private List<ProductSummaryResult> toResults(SearchResponse<ProductDocument> response) {
        return response.hits().hits().stream()
                .map(Hit::source)
                .filter(doc -> doc != null)
                .map(doc -> new ProductSummaryResult(
                        Integer.parseInt(doc.getId()),
                        doc.getComId(),
                        doc.getCode(),
                        doc.getName(),
                        doc.getInPrice() != null ? doc.getInPrice() : BigDecimal.ZERO,
                        doc.getOutPrice() != null ? doc.getOutPrice() : BigDecimal.ZERO,
                        doc.getActive()))
                .toList();
    }
}
