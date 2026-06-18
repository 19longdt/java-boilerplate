# Fault Tolerance & Circuit Breaker Rules

> Áp dụng cho **outbound HTTP call** đến external service.
> **Không áp dụng** cho: inbound REST, DB call (HikariCP đủ), Kafka consumer (có DLQ riêng).
> Mọi ví dụ minh họa bằng `ExternalPricingClient` từ template.
> Xem thêm: [ADR-0012](../ADR/0012-circuit-breaker-rest-resilience4j.md)

---

## 1. Phạm vi áp dụng

| Tình huống | Áp dụng Resilience4j? | Lý do |
|------------|-----------------------|-------|
| Gọi REST external service | **Bắt buộc** | Không kiểm soát được SLA external |
| Gọi MSSQL / PostgreSQL | Không — HikariCP đủ | Connection pool + timeout cấu hình sẵn |
| Gọi Elasticsearch | Không bắt buộc | ES là read-only replica; lỗi → degrade gracefully |
| Kafka consumer | Không — DLQ riêng | Kafka retry + DLT là cơ chế riêng |
| Inbound REST | Không | Không gọi ra ngoài |

---

## 2. 3 lớp BẮT BUỘC — thứ tự quan trọng

```
Request ──▶ TimeLimiter ──▶ CircuitBreaker ──▶ Retry ──▶ external service
                │                  │                │
              timeout          open? fallback    transient?
```

| Lớp | Vai trò | Hậu quả nếu thiếu |
|-----|---------|-------------------|
| `TimeLimiter` (ngoài cùng) | Fail fast sau N giây, không chờ TCP timeout | Thread bị giữ → thread pool starvation |
| `CircuitBreaker` (giữa) | Sau ngưỡng failure rate, mở circuit → fallback ngay không thử nữa | Retry liên tục bão hòa external service đang lỗi |
| `Retry` (trong cùng) | Tự phục hồi transient error (connection refused, 503) | Transient error không tự hồi phục |

`@TimeLimiter` yêu cầu method return `CompletableFuture<T>`.

---

## 3. Vị trí annotation — outbound adapter, KHÔNG Service

```java
// ĐÚNG — đặt trên class trong application/client/
@Component
public class ExternalPricingClient {

    private static final Logger LOG = LoggerFactory.getLogger(ExternalPricingClient.class);
    private final RestClient restClient;

    /**
     * Lấy giá hiệu dụng từ pricing service bên ngoài.
     *
     * @param request thông tin sản phẩm cần tính giá
     * @return pricing result hoặc defaultPricing() khi circuit mở
     */
    @CircuitBreaker(name = "externalPricing", fallbackMethod = "pricingFallback")
    @Retry(name = "externalPricing")
    @TimeLimiter(name = "externalPricing")
    public CompletableFuture<PricingResult> getPricing(PricingRequest request) {
        return CompletableFuture.supplyAsync(() ->
            restClient.post().uri("/pricing").body(request).retrieve().body(PricingResult.class));
    }

    private CompletableFuture<PricingResult> pricingFallback(PricingRequest req, Throwable ex) {
        LOG.warn("Circuit open for externalPricing: {}", ex.getMessage());
        return CompletableFuture.completedFuture(PricingResult.defaultPricing());
    }
}

// SAI — annotation trên Service; Service không biết circuit breaker tồn tại
@Service
public class ProductPricingService {
    @CircuitBreaker(...)  // KHÔNG
    public void updateBasePrice(UpdateBasePriceCommand cmd) { ... }
}
```

---

## 4. Fallback — write vs read

Phân biệt rõ: read enrichment có thể degrade gracefully, write không được.

```java
// Read enrichment — partial/default result OK
private CompletableFuture<PricingResult> pricingFallback(PricingRequest req, Throwable ex) {
    LOG.warn("externalPricing unavailable, using default: {}", ex.getMessage());
    return CompletableFuture.completedFuture(PricingResult.defaultPricing());
}

// Write operation — BẮT BUỘC throw BusinessException (503), KHÔNG return default
private CompletableFuture<InventoryResult> inventoryFallback(InventoryRequest req, Throwable ex) {
    LOG.warn("externalInventory circuit open: {}", ex.getMessage());
    return CompletableFuture.failedFuture(
        new SystemException("INVENTORY_SERVICE_UNAVAILABLE",
            "Dịch vụ kho tạm thời không khả dụng"));
}
```

---

## 5. Instance riêng per external service

Không dùng 1 config chung — mỗi external service có SLA khác nhau:

```yaml
resilience4j:
  circuitbreaker:
    instances:
      externalPricing:
        sliding-window-size: 10
        failure-rate-threshold: 50       # 50% failure trong 10 calls → open
        wait-duration-in-open-state: 30s
        permitted-number-of-calls-in-half-open-state: 3
        ignore-exceptions:
          - com.company.boilerplate.domain.exception.BadRequestException  # 4xx không tính failure
      externalInventory:
        sliding-window-size: 10
        failure-rate-threshold: 30       # inventory quan trọng hơn — ngưỡng thấp hơn
        wait-duration-in-open-state: 60s
        ignore-exceptions:
          - com.company.boilerplate.domain.exception.BadRequestException

  retry:
    instances:
      externalPricing:
        max-attempts: 3
        wait-duration: 500ms
        exponential-backoff-multiplier: 2
        ignore-exceptions:
          - org.springframework.web.client.HttpClientErrorException   # KHÔNG retry 4xx
      externalInventory:
        max-attempts: 2                  # write — ít retry hơn

  timelimiter:
    instances:
      externalPricing:
        timeout-duration: 3s
      externalInventory:
        timeout-duration: 5s
```

---

## 6. Retry — không retry 4xx

4xx là lỗi client — retry vô ích, chỉ làm tăng tải:

```yaml
retry:
  instances:
    externalPricing:
      ignore-exceptions:
        - org.springframework.web.client.HttpClientErrorException  # 400, 401, 403, 404, 409...
```

Chỉ retry: 5xx (server error), connection refused, socket timeout.

---

## 7. Gotcha — 3 lỗi phổ biến

| Gotcha | Hậu quả | Fix |
|--------|---------|-----|
| **Self-invocation**: gọi method `@CircuitBreaker` từ cùng class | AOP proxy bypass → annotation hoàn toàn không hoạt động, **không báo lỗi** | Outbound client phải là class riêng, inject vào service |
| **Thiếu `spring-boot-starter-aop`** trong classpath | Annotation bị bỏ qua im lặng | Verify bằng integration test CircuitBreakerIT |
| **`@TimeLimiter` trên method sync** (không return `CompletableFuture`) | `IllegalStateException` hoặc timeout không hoạt động | Wrap: `CompletableFuture.supplyAsync(() -> ...)` |

```java
// Ví dụ self-invocation — NGUY HIỂM vì không có lỗi compile, test unit cũng pass
@Component
public class ExternalPricingClient {

    @CircuitBreaker(name = "externalPricing", fallbackMethod = "fallback")
    public CompletableFuture<PricingResult> getPricing(PricingRequest req) { ... }

    public CompletableFuture<PricingResult> getPricingWithRetry(PricingRequest req) {
        return getPricing(req);   // SAI — gọi trực tiếp, không qua proxy → @CircuitBreaker bị bypass
    }
}
```

---

## 8. Observability — Micrometer + actuator

```yaml
management:
  health:
    circuitbreakers:
      enabled: true
  endpoint:
    health:
      show-details: always
```

- `/actuator/health` → hiển thị `CLOSED` / `OPEN` / `HALF_OPEN` cho từng circuit
- Micrometer tự expose metrics:
  - `resilience4j_circuitbreaker_state{name="externalPricing"}` — 0=CLOSED, 1=OPEN, 2=HALF_OPEN
  - `resilience4j_circuitbreaker_failure_rate{name="externalPricing"}`
  - `resilience4j_circuitbreaker_calls_total{name="externalPricing",kind="successful|failed|ignored"}`

**Alert bắt buộc** khi `state = OPEN` kéo dài > `wait-duration-in-open-state`.

---

## Checklist

- [ ] Annotation đặt trên **outbound adapter** (`application/client/`), KHÔNG trên application service
- [ ] Method return `CompletableFuture<T>`
- [ ] Mỗi external service có **instance config riêng** (`resilience4j.circuitbreaker.instances.{name}`)
- [ ] `ignore-exceptions` chứa `BadRequestException` (hoặc `HttpClientErrorException`)
- [ ] Fallback write → **throw `SystemException` (503)**; read enrichment → return default
- [ ] `spring-boot-starter-aop` có trong `pom.xml`
- [ ] KHÔNG retry 4xx
- [ ] Integration test: WireMock trả 500 × 10 → verify `cb.getState() == OPEN` + fallback được gọi
