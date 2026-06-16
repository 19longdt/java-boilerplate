# Performance & Concurrency Rules

> **Nguyên tắc nền: Đo trước khi tối ưu.**
> Profile → Identify bottleneck → Fix → Verify. Cấm tối ưu dựa trên phỏng đoán.
> Mọi ví dụ minh họa bằng module `Product` / multi-datasource / ES của template.

---

## 1. Thread Pool & Executor

### 1.1 Các thread pool trong Spring Boot

| Thread Pool | Mục đích | Default | Cấu hình |
|-------------|---------|---------|---------|
| Tomcat thread pool | Xử lý HTTP request | 200 threads | `server.tomcat.threads.*` |
| `@Async` executor | Task bất đồng bộ | `SimpleAsyncTaskExecutor` (KHÔNG pool!) | Custom `TaskExecutor` bean |
| `@Scheduled` pool | Scheduled task | 1 thread | `SchedulingConfigurer` |
| `ForkJoinPool.commonPool` | Parallel stream, CompletableFuture default | CPU cores | JVM arg |

### 1.2 Sizing Formula

```
CPU-bound:  pool size = N_cpu + 1
I/O-bound:  pool size = N_cpu × (1 + Wait_time / Compute_time)
```

Ví dụ: 4 CPU, gọi external API 200ms, compute 20ms → `4 × (1 + 200/20) = 44 threads`.

### 1.3 Cấu hình chuẩn (config bean trong `AsyncConfig`)

```java
@Configuration
@EnableAsync
public class AsyncConfig {

    /** I/O-bound pool — external API call, email, CDC sync. */
    @Bean("ioTaskExecutor")
    public TaskExecutor ioTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(10);
        executor.setMaxPoolSize(50);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("io-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }

    /** CPU-bound pool — tính toán, transform, compression. */
    @Bean("cpuTaskExecutor")
    public TaskExecutor cpuTaskExecutor() {
        int cores = Runtime.getRuntime().availableProcessors();
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(cores + 1);
        executor.setMaxPoolSize(cores + 1);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("cpu-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }
}
```

### 1.4 Quy tắc bắt buộc

- **CẤM** dùng default `SimpleAsyncTaskExecutor` cho `@Async` — nó tạo thread mới cho mỗi task, không pool
- `@Async` phải **chỉ định tên executor**: `@Async("ioTaskExecutor")`
- **Tách pool** I/O-bound vs CPU-bound — tránh thread starvation
- Queue capacity **hữu hạn** (cấm unbounded → OOM ẩn) + rejection policy
- **Java 21**: ưu tiên Virtual Threads cho I/O-bound thay vì tự sizing pool (xem mục 9.5 CODING_RULES.md)

---

## 2. @Async + @Transactional Safety

> ⚠️ `@Transactional` KHÔNG propagate sang `@Async` thread — mỗi async thread có transaction riêng.

```java
// NGUY HIỂM — transaction caller KHÔNG bao trùm async task
@Transactional
public void createProduct(CreateProductCommand cmd) {
    productRepository.save(cmd);
    asyncNotificationService.notify(cmd.comId()); // @Async — chạy ngoài transaction
    // Nếu notify fail → product đã commit nhưng notification mất
}

// AN TOÀN — dùng @TransactionalEventListener, chạy SAU commit
@Transactional
public void createProduct(CreateProductCommand cmd) {
    ProductResult result = productRepository.save(cmd);
    eventPublisher.publishEvent(new ProductCreatedEvent(result.id(), result.comId()));
    // Listener chạy sau commit, tự có transaction riêng
}

@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
@Async("ioTaskExecutor")
public void onProductCreated(ProductCreatedEvent event) {
    notificationService.sendCreatedNotification(event.productId());
}
```

**Gotcha: self-invocation bypass proxy**

```java
// BAD — gọi @Async nội bộ cùng class → Spring AOP proxy bị bypass → chạy đồng bộ
@Service
public class ProductCatalogService {
    @Async("ioTaskExecutor")
    public void asyncHelper() { ... }

    public void createProduct(CreateProductCommand cmd) {
        asyncHelper(); // KHÔNG async — self-invocation
    }
}

// GOOD — inject class riêng chứa @Async method
@Service
public class ProductCatalogService {
    private final ProductNotificationHelper notificationHelper; // class riêng

    public void createProduct(CreateProductCommand cmd) {
        notificationHelper.sendAsync(cmd); // đúng — qua Spring proxy
    }
}
```

---

## 3. Concurrency Safety — An toàn đa luồng

> `@Service` là **singleton** → được gọi đồng thời từ REST/gRPC/MQ. Mọi field phải stateless.

### 3.1 Mutable field trong singleton — cấm

```java
// BAD — mutable field trong @Service
@Service
public class ProductImportService {
    private int importCount = 0;               // race condition
    private List<String> errors = new ArrayList<>();  // không thread-safe
    private SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd"); // không thread-safe
}

// GOOD — immutable hoặc thread-safe
@Service
public class ProductImportService {
    private final AtomicInteger importCount = new AtomicInteger(0);   // ArchUnit R12: final
    // errors là local variable trong method, không phải field
    private static final DateTimeFormatter DATE_FMT =
        DateTimeFormatter.ofPattern("yyyy-MM-dd");  // immutable, thread-safe
}
```

### 3.2 Anti-patterns checklist

| Anti-pattern | Hậu quả | Fix |
|---|---|---|
| Mutable field trong `@Service` | Race condition | `final` + immutable hoặc `Atomic*` |
| `SimpleDateFormat` shared | Format sai, exception | `DateTimeFormatter` (immutable) |
| `HashMap` shared giữa threads | Infinite loop, data corruption | `ConcurrentHashMap` |
| `ArrayList` shared giữa threads | `ConcurrentModificationException` | `CopyOnWriteArrayList` hoặc sync |
| `@Async` gọi nội bộ cùng class | Chạy đồng bộ (proxy bypass) | Tách class riêng |
| Double-checked locking thiếu `volatile` | Object chưa init xong | Thêm `volatile` hoặc dùng holder pattern |
| Nested `synchronized` (lock ordering sai) | Deadlock | Lock ordering nhất quán hoặc `tryLock` |

---

## 4. ThreadLocal / Tenant Context Safety

> Quan trọng đặc biệt với project này — `TenantContext` là ThreadLocal routing multi-datasource.
> **Thread pool tái dùng thread** → nếu không clear, tenant của request trước leak sang request sau → **query sai DB**.

```java
// TenantInterceptor — BẮT BUỘC clear trong afterCompletion
public class TenantInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, ...) {
        String tenant = Optional.ofNullable(request.getHeader("X-Tenant-Id")).orElse("mssql");
        TenantContext.set(tenant);
        MDC.put("tenant", tenant);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest req, HttpServletResponse res,
                                Object handler, Exception ex) {
        TenantContext.clear();  // BẮT BUỘC — tránh leak tenant qua thread pool
        MDC.remove("tenant");
    }
}
```

**Quy tắc:**
- `TenantContext.clear()` trong `afterCompletion` cho REST interceptor
- `TenantContext.clear()` trong `onCommit()`/`finally` cho Kafka `ConsumerInterceptor`
- `TenantContext.clear()` trong `finally` cho bất kỳ async task nào set tenant

**Java 21:** Cân nhắc `ScopedValue` thay `ThreadLocal` — tự cleanup khi scope kết thúc, không cần `remove()` thủ công.

---

## 5. Parallel Processing

### 5.1 Parallel Stream — Decision Tree

```
Dùng parallel stream KHI:
  ✅ CPU-bound computation (tính toán, transform, encode)
  ✅ Dataset lớn (> 10,000 phần tử)
  ✅ Stateless operation (không mutate shared state)
  ✅ Splitable data source (ArrayList, array)

KHÔNG dùng parallel stream KHI:
  ❌ I/O-bound (gọi ES/DB/API) — dùng CompletableFuture + executor riêng
  ❌ Dataset nhỏ (overhead > benefit)
  ❌ Trong servlet thread (chiếm ForkJoinPool.commonPool — ảnh hưởng toàn app)
  ❌ Cần ordering chặt chẽ
  ❌ Có side effect (mutate shared collection)
  ❌ LinkedList (không splitable hiệu quả)
```

### 5.2 Safety — không mutate shared state

```java
// BAD — mutate shared list trong parallel stream
List<String> results = new ArrayList<>();
products.parallelStream().forEach(p -> results.add(p.code())); // ConcurrentModificationException

// GOOD — dùng Collector
List<String> results = products.parallelStream()
    .map(ProductResult::code)
    .collect(Collectors.toList());
```

### 5.3 I/O Fan-out — CompletableFuture

```java
// Ví dụ từ ProductCatalogService: đọc đồng thời nhiều nguồn
public ProductDetailResult getProductDetail(int productId) {
    CompletableFuture<ProductResult> productFuture =
        CompletableFuture.supplyAsync(() -> productRepository.findById(productId)
            .orElseThrow(() -> new ProductNotFoundException(productId)), ioTaskExecutor);

    CompletableFuture<List<PriceTierResult>> tiersFuture =
        CompletableFuture.supplyAsync(() -> pricingRepository.findTiers(productId), ioTaskExecutor);

    CompletableFuture<List<ProductRelationshipResult>> relsFuture =
        CompletableFuture.supplyAsync(() -> relationshipRepository.findAll(productId), ioTaskExecutor);

    CompletableFuture.allOf(productFuture, tiersFuture, relsFuture).join();

    return new ProductDetailResult(productFuture.join(), tiersFuture.join(), relsFuture.join());
}
```

### 5.4 Timeout handling (Java 11+)

```java
// Throw TimeoutException sau 3s
CompletableFuture<PricingResult> future = CompletableFuture
    .supplyAsync(() -> externalPricingClient.getPricing(request), ioTaskExecutor)
    .orTimeout(3, TimeUnit.SECONDS)
    .exceptionally(ex -> PricingResult.defaultPricing());

// Trả default value khi timeout (không throw)
CompletableFuture<PricingResult> future = CompletableFuture
    .supplyAsync(() -> externalPricingClient.getPricing(request), ioTaskExecutor)
    .completeOnTimeout(PricingResult.defaultPricing(), 3, TimeUnit.SECONDS);
```

---

## 6. Caching (Redis)

### 6.1 Quy tắc bắt buộc

| Rule | Lý do |
|------|-------|
| Cache key **bắt buộc chứa tenantId** | Multi-tenant: thiếu tenant → KH A thấy data KH B |
| Mọi cache có TTL | Cấm cache vô hạn → stale data + OOM |
| `maxmemory-policy` cấu hình trên Redis server | Eviction khi đầy memory |
| Evict SAU commit (dùng `@TransactionalEventListener`) | Evict trước commit → read lại giá trị cũ nếu rollback |

### 6.2 Cache key pattern

```java
// Key format: "products:{tenantId}:{productId}"
@Cacheable(
    value = "products",
    key = "#root.methodName + ':' + T(com.company.boilerplate.persistence.relational.routing.TenantContext).get() + ':' + #id"
)
@Transactional(readOnly = true)
public ProductResult getProductById(int id) { ... }
```

### 6.3 Evict SAU commit

```java
// SAAT — @CacheEvict bị gọi trước commit → nếu rollback thì cache xóa nhưng DB vẫn cũ
@Transactional
@CacheEvict(value = "products", key = "...")
public void updateBasePrice(UpdateBasePriceCommand cmd) { ... } // KHÔNG NÊN

// ĐÚNG — publish event, evict sau commit
@Transactional
public void updateBasePrice(UpdateBasePriceCommand cmd) {
    // ... business logic
    eventPublisher.publishEvent(new ProductPriceUpdatedEvent(cmd.productId(), TenantContext.get()));
}

@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
public void evictProductCache(ProductPriceUpdatedEvent event) {
    cacheManager.getCache("products")
        .evict("getProductById:" + event.tenant() + ":" + event.productId());
}
```

### 6.4 Cache pitfalls

| Pitfall | Hậu quả | Fix |
|---------|---------|-----|
| Cache stampede | Nhiều thread cùng load khi expire | `refreshAfterWrite()` (Caffeine) |
| Cache penetration | Null bypass cache, DB bị hammer | Cache null với TTL ngắn |
| OOM từ unbounded cache | Heap bị chiếm | Luôn set `maximumSize` / TTL |

---

## 7. API Layer

### 7.1 Pagination bắt buộc

```java
// CẤM trả toàn bộ dataset — đặc biệt search ES
// BAD
public List<ProductResult> searchProducts(ProductQuery query) {
    return productSearchRepository.searchAll(query); // full dataset
}

// GOOD
public Page<ProductSearchResult> searchProducts(ProductQuery query, Pageable pageable) {
    return productSearchRepository.search(query, pageable); // paginated
}
```

- List/search API bắt buộc `Pageable` — default page size ≤ 50, max ≤ 200
- Bật response compression:
  ```yaml
  server.compression.enabled: true
  server.compression.min-response-size: 1024
  ```

### 7.2 HTTP Client connection pool

Khi gọi external service (outbound), cấu hình connection pool:

```java
@Bean
public RestClient restClient() {
    HttpComponentsClientHttpRequestFactory factory =
        new HttpComponentsClientHttpRequestFactory(
            HttpClients.custom()
                .setMaxConnTotal(100)
                .setMaxConnPerRoute(20)
                .evictExpiredConnections()
                .build());
    return RestClient.builder()
        .requestFactory(factory)
        .build();
}
```

---

## 8. Serialization

### 8.1 Jackson ObjectMapper tối ưu

```java
@Bean
public ObjectMapper objectMapper() {
    return new ObjectMapper()
        .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)   // ISO-8601
        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES) // forward compat
        .setSerializationInclusion(JsonInclude.Include.NON_NULL)    // bỏ null field
        .registerModule(new JavaTimeModule());
}
```

### 8.2 Payload reduction

- `@JsonInclude(NON_NULL)` — bỏ null field khỏi response
- `@JsonIgnore` — ẩn field không cần expose (internal, sensitive)
- Response DTO chỉ chứa field client thực sự cần

---

## 9. Memory & GC

### 9.1 Heap sizing cho server on-premise

```bash
# Trong deploy/start.sh
java -XX:+UseG1GC \
     -XX:MaxRAMPercentage=75.0 \
     -XX:InitialRAMPercentage=50.0 \
     -XX:MaxGCPauseMillis=200 \
     -XX:StartFlightRecording=filename=app.jfr,maxsize=100m \
     -Xlog:gc*:file=gc.log:time,uptime \
     -jar app.jar
```

- Dùng `-XX:MaxRAMPercentage` thay `-Xmx` cố định
- Để lại ~25% RAM cho metaspace, thread stack, native memory
- GC log bật sẵn ở production để phân tích sau sự cố

### 9.2 Memory leak patterns phổ biến

| Pattern | Nguyên nhân | Fix |
|---------|------------|-----|
| Static collection tăng mãi | `static Map` thêm không xóa | Cache với eviction (Caffeine) |
| ThreadLocal không clear | Thread pool tái dùng thread | `remove()` trong `finally` |
| Event listener không unregister | Listener tích lũy | `@PreDestroy` cleanup |
| Large object trong HTTP session | Session giữ object lớn | Chỉ lưu ID, lazy load |

### 9.3 Profiling workflow

```bash
# 1. Bật JFR
java -XX:StartFlightRecording=duration=60s,filename=app.jfr -jar app.jar

# 2. Heap dump khi nghi ngờ memory leak
jcmd <pid> GC.heap_dump /tmp/heap.hprof

# 3. Phân tích với Eclipse MAT hoặc VisualVM
# 4. GC log (đã bật ở start.sh)
```

---

## Checklist Review PR — Performance

Dùng khi review PR có liên quan đến performance/concurrency:

### Thread & Concurrency
- [ ] `@Async` có chỉ định executor name không?
- [ ] Thread pool size phù hợp workload type (I/O vs CPU)?
- [ ] Không có mutable field trong `@Service` singleton?
- [ ] `TenantContext.clear()` được gọi trong `afterCompletion` / `finally`?
- [ ] `@Transactional` + `@Async` có boundary rõ ràng?
- [ ] Parallel stream chỉ dùng cho CPU-bound, stateless, large dataset?
- [ ] Không gọi `@Async` nội bộ cùng class (proxy bypass)?

### Caching
- [ ] Cache key chứa `tenantId`?
- [ ] Mọi cache có TTL?
- [ ] Cache eviction đồng bộ SAU commit (không trước)?
- [ ] Xử lý cache stampede (nếu cache hot)?

### API & Serialization
- [ ] Response compression bật?
- [ ] HTTP client (outbound) có connection pool?
- [ ] List API có pagination? Default page size hợp lý?
- [ ] `@JsonInclude(NON_NULL)` — bỏ null field?

### Memory
- [ ] Server dùng `MaxRAMPercentage` thay `-Xmx` cố định?
- [ ] Không có static collection tăng vô hạn?
- [ ] GC log bật ở production config?
