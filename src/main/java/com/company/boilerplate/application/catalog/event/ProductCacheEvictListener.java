package com.company.boilerplate.application.catalog.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Evicts stale entries from the {@code products} cache after the mutating transaction commits.
 *
 * <p>Using {@code AFTER_COMMIT} phase ensures the cache is only cleared when the write is durable —
 * a rollback leaves the existing cache entry intact (ADR-0401).
 */
@Component
public class ProductCacheEvictListener {

    private static final Logger LOG = LoggerFactory.getLogger(ProductCacheEvictListener.class);

    private final CacheManager cacheManager;

    /**
     * Creates the listener with the cache manager used for eviction.
     *
     * @param cacheManager Spring cache manager that holds the {@code products} cache
     */
    public ProductCacheEvictListener(CacheManager cacheManager) {
        this.cacheManager = cacheManager;
    }

    /**
     * Clears the {@code products} cache after the enclosing transaction commits.
     *
     * @param event eviction event carrying the mutated product coordinates
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onEvict(ProductCacheEvictEvent event) {
        Cache cache = cacheManager.getCache("products");
        if (cache != null) {
            cache.clear();
            LOG.debug("Evicted products cache after product id={} mutation", event.productId());
        }
    }
}
