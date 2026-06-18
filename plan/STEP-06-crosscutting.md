# STEP-06: Cross-cutting — Redis Cache + Tenant Context Propagation

## Mục tiêu

Implement 2 cross-cutting concern quan trọng nhất:

**Redis cache** cho `ProductCatalogService`:
- `getProductById` → `@Cacheable` với key gồm `tenantId`
- `createProduct` / `updateBasePrice` → `@CacheEvict` sau khi commit

**Tenant context propagation**:
- REST: `HandlerInterceptor` đọc header `X-Tenant-Id` → set `TenantContext`
- gRPC: interceptor đọc metadata
- Kafka: `ConsumerInterceptor` đọc header message
- **PHẢI clear `TenantContext`** trong `afterCompletion` / `finally` (tránh leak qua thread pool)

---

## ADR ràng buộc

| ADR | Quyết định liên quan |
|-----|---------------------|
| ADR-0002 | `TenantContext.clear()` BẮT BUỘC sau mỗi request — routing sai nếu leak |
| ADR-0006 | Cache key BẮT BUỘC chứa tenant id; TTL bắt buộc; evict SAU commit |
| ADR-0011 | R10 (constructor injection), R11 (Logger), R12 (final fields trong @Service) |

---

## Prerequisite

- STEP-04 (`TenantContext` đã tạo trong `infrastructure/relational/routing/`)
- STEP-05 (`ProductCatalogService` methods đang dùng)

---

## Files cần tạo / sửa

```
src/main/java/com/company/boilerplate/
├── common/
│   └── tenant/
│       ├── TenantInterceptor.java              ← HandlerInterceptor (REST)
│       ├── TenantGrpcInterceptor.java          ← ServerInterceptor (gRPC)
│       └── TenantKafkaInterceptor.java         ← ConsumerInterceptor (Kafka)
├── config/
│   ├── RedisConfig.java                        ← RedisCacheManager, serializer, TTL defaults
│   ├── WebMvcConfig.java                       ← đăng ký TenantInterceptor
│   └── KafkaConfig.java                        ← DLQ + TenantKafkaInterceptor + retry config
└── application/
    └── catalog/
        └── ProductCatalogService.java          ← SỬA: thêm @Cacheable/@CacheEvict
```

---

## Chi tiết thực hiện

### Redis Cache Config

```java
@Configuration
@EnableCaching
public class RedisConfig {

    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory factory) {
        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration.defaultCacheConfig()
            .entryTtl(Duration.ofMinutes(10))
            .serializeKeysWith(RedisSerializationContext.SerializationPair
                .fromSerializer(new StringRedisSerializer()))
            .serializeValuesWith(RedisSerializationContext.SerializationPair
                .fromSerializer(new GenericJackson2JsonRedisSerializer()));

        return RedisCacheManager.builder(factory)
            .cacheDefaults(defaultConfig)
            .withCacheConfiguration("products", defaultConfig.entryTtl(Duration.ofMinutes(10)))
            .build();
    }
}
```

**Bật/tắt** qua `app.cache.type=redis|none` — `ConditionalOnProperty` trên `RedisConfig`.

### ProductCatalogService — Cache Annotations

```java
// Key BẮT BUỘC chứa tenantId (ADR-0006) — routing theo tenant, tránh rò rỉ data KH khác
@Cacheable(value = "products", key = "#root.methodName + ':' + T(com.company.boilerplate.infrastructure.relational.routing.TenantContext).get() + ':' + #id")
@Transactional(readOnly = true)
public ProductResult getProductById(int id) { ... }

// Evict SAU khi transaction commit — dùng @TransactionalEventListener
@Transactional
public ProductResult createProduct(CreateProductCommand command) {
    ProductResult result = ...;
    // Publish internal evict event SAU commit
    applicationEventPublisher.publishEvent(new ProductCacheEvictEvent(command.comId(), result.id()));
    return result;
}

// @TransactionalEventListener trong CacheEvictListener — chạy SAU commit
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
public void onEvict(ProductCacheEvictEvent event) {
    cacheManager.getCache("products").evict(buildKey(event));
}
```

**Lý do dùng `@TransactionalEventListener` thay vì `@CacheEvict` trực tiếp:** `@CacheEvict` evict ngay khi method return, trước khi transaction commit → nếu transaction rollback thì cache đã bị xóa nhưng data cũ vẫn còn trong DB → inconsistent.

### TenantInterceptor (REST)

```java
public class TenantInterceptor implements HandlerInterceptor {

    private static final String TENANT_HEADER = "X-Tenant-Id";
    private static final String DEFAULT_TENANT = "mssql";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String tenant = Optional.ofNullable(request.getHeader(TENANT_HEADER)).orElse(DEFAULT_TENANT);
        TenantContext.set(tenant);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest req, HttpServletResponse res, Object handler, Exception ex) {
        TenantContext.clear();  // BẮT BUỘC — tránh leak qua thread pool (ADR-0002)
    }
}
```

### TenantGrpcInterceptor

Implement `ServerInterceptor`, đọc `Metadata.Key` `"x-tenant-id"` → `TenantContext.set()`, dùng `Context.current().withValue(...)` để propagate qua async gRPC thread.

### TenantKafkaInterceptor

Implement `ConsumerInterceptor<String, Object>`, đọc `ConsumerRecord.headers()` `"x-tenant-id"` → `TenantContext.set()`. `onCommit()` → `TenantContext.clear()`.

### MDC propagation

Trong mỗi interceptor sau khi set `TenantContext`, cũng set `MDC.put("tenant", tenant)` để tenant xuất hiện trong log (ADR-0008 yêu cầu field `tenant` trong log JSON).

---

## Coding Rules Checklist

| Rule | Kiểm tra |
|------|---------|
| R10 | `TenantInterceptor`, `RedisConfig` dùng constructor injection |
| R11 | Logger `private static final` trong mọi interceptor |
| R12 | Final fields trong `@Service` — sau khi thêm cache, `ProductCatalogService` vẫn còn final fields |
| ADR-0006 | Cache key chứa tenant id; TTL set; evict sau commit không trước |
| ADR-0002 | `TenantContext.clear()` trong `afterCompletion` / `finally` mọi entry point |

---

## Acceptance Criteria (Verify)

1. `mvn test` PASS — thêm unit test: `getProductById` với cùng key 2 lần → repository chỉ được gọi 1 lần (cache hit lần 2).
2. Cache key format: `"getProductById:mssql:123"` — chứa tenant và id.
3. `TenantContext.get()` trong `afterCompletion` trả `null` (đã clear).
4. `ProductCatalogService` sau khi thêm cache vẫn pass ArchUnit R9 (không @Transactional ngoài application), R12 (fields final).
5. Test tenant isolation: tenant A không thấy cache của tenant B (key khác nhau).
6. Bật `app.cache.type=none` → `@Cacheable` không hoạt động (NoCacheManager), service vẫn chạy bình thường.
