package com.company.boilerplate.domain.catalog.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.company.boilerplate.domain.catalog.model.ProductSummaryResult;
import com.company.boilerplate.domain.catalog.query.ProductSearchQuery;

/** Read-only search repository contract backed by Elasticsearch. */
public interface ProductSearchRepository {

    /**
     * Searches product summaries from the search index.
     *
     * @param query search filter
     * @param pageable page request
     * @return paged search results
     */
    Page<ProductSummaryResult> search(ProductSearchQuery query, Pageable pageable);
}
