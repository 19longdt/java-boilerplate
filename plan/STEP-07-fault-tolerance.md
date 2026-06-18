# STEP-07: Fault Tolerance — Resilience4j Circuit Breaker + Retry + TimeLimiter

## Mục tiêu

Implement fault tolerance pattern cho mọi outbound HTTP call sang external service:
- Outbound client mẫu trong `application/client/` với đầy đủ 3 lớp decorator
- Cấu hình Resilience4j per-instance trong `application.yml`
- Fallback rõ ràng (throw `BusinessException` cho write, partial result cho read)
- Actuator health endpoint expose trạng thái circuit
- Circuit breaker test placeholder cho STEP-09

Annotation đặt trên **outbound adapter**, KHÔNG trên Service (ADR-0012).

---

## ADR ràng buộc

| ADR | Quyết định liên quan |
|-----|---------------------|
| ADR-0012 | Circuit Breaker + Retry + TimeLimiter cho outbound REST; annotation trên adapter không Service; `spring-boot-starter-aop` bắt buộc; `CompletableFuture` bắt buộc cho `@TimeLimiter` |
| ADR-0011 | R10 (constructor injection), R12 (final fields nếu client là @Service) |

---

## Prerequisite

- STEP-01 (`spring-boot-starter-aop` đã có trong pom.xml, `resilience4j-spring-boot3` đã có)
- STEP-02 (domain exceptions đã có trong `domain/exception/`: `SystemException`, `BaseException`, v.v.)

---

## Files cần tạo / sửa

```
src/main/java/com/company/boilerplate/
└── application/
    └── client/
        ├── ExternalPricingClient.java          ← mẫu: gọi external pricing service
        ├── ExternalInventoryClient.java        ← mẫu: gọi external inventory service
        └── dto/
            ├── PricingRequest.java             ← record
            ├── PricingResult.java              ← record
            ├── InventoryRequest.java           ← record
            └── InventoryResult.java            ← record

src/main/resources/
└── application.yml                             ← SỬA: thêm resilience4j instance config
```

---

## Chi tiết thực hiện

### Thứ tự 3 lớp decorator (ngoài → trong)

```
TimeLimiter → CircuitBreaker → Retry
```

Khi external service chậm: TimeLimiter cancel sau 5s → CircuitBreaker tính là failure → sau ngưỡng mở circuit → Retry không còn cơ hội chạy (circuit open).

### ExternalPricingClient — mẫu đầy đủ

```java
@Component
public class ExternalPricingClient {

    private static final Logger log = LoggerFactory.getLogger(ExternalPricingClient.class);
    private final RestClient restClient;  // Spring 6 RestClient

    // Constructor injection — không @Autowired field (R10)

    @CircuitBreaker(name = "externalPricing", fallbackMethod = "pricingFallback")
    @Retry(name = "externalPricing")
    @TimeLimiter(name = "externalPricing")
    public CompletableFuture<PricingResult> getPricing(PricingRequest request) {
        return CompletableFuture.supplyAsync(() ->
            restClient.post()
                .uri("/pricing")
                .body(request)
                .retrieve()
                .body(PricingResult.class));
    }

    // Fallback cho read enrichment — partial result OK (ADR-0012)
    private CompletableFuture<PricingResult> pricingFallback(PricingRequest request, Throwable ex) {
        log.warn("Circuit open for externalPricing, using default pricing: {}", ex.getMessage());
        return CompletableFuture.completedFuture(PricingResult.defaultPricing());
    }
}
```

### ExternalInventoryClient — mẫu write operation

```java
@Component
public class ExternalInventoryClient {

    @CircuitBreaker(name = "externalInventory", fallbackMethod = "inventoryFallback")
    @Retry(name = "externalInventory")
    @TimeLimiter(name = "externalInventory")
    public CompletableFuture<InventoryResult> reserveStock(InventoryRequest request) {
        return CompletableFuture.supplyAsync(() -> ...);
    }

    // Fallback cho write — PHẢI throw, không trả default (ADR-0012)
    private CompletableFuture<InventoryResult> inventoryFallback(InventoryRequest request, Throwable ex) {
        log.warn("Circuit open for externalInventory: {}", ex.getMessage());
        return CompletableFuture.failedFuture(
            new SystemException("INVENTORY_SERVICE_UNAVAILABLE",
                "Dịch vụ kho tạm thời không khả dụng"));
        // SystemException → HTTP 500 (GlobalExceptionHandler trong presentation/ map type → status)
    }
}
```

### application.yml — Resilience4j instances

Thêm vào `application.yml` (bổ sung vào defaults đã có ở STEP-01):

```yaml
resilience4j:
  circuitbreaker:
    instances:
      externalPricing:
        base-config: default
        sliding-window-size: 10
        failure-rate-threshold: 50
        wait-duration-in-open-state: 30s
        ignore-exceptions:
          - com.company.boilerplate.domain.exception.BadRequestException
      externalInventory:
        base-config: default
        failure-rate-threshold: 30      # inventory quan trọng hơn — ngưỡng thấp hơn
        wait-duration-in-open-state: 60s
  retry:
    instances:
      externalPricing:
        base-config: default
        max-attempts: 3
      externalInventory:
        base-config: default
        max-attempts: 2             # write operation — ít retry hơn
  timelimiter:
    instances:
      externalPricing:
        timeout-duration: 3s        # SLA pricing service = 2s
      externalInventory:
        timeout-duration: 5s
```

### Actuator health

Đã có trong `application.yml` (STEP-01):
```yaml
management.health.circuitbreakers.enabled: true
```
`/actuator/health` → hiển thị `CLOSED`/`OPEN`/`HALF_OPEN` cho từng circuit.

### Gotcha bắt buộc kiểm tra (ADR-0012)

| Gotcha | Cách tránh |
|--------|-----------|
| Self-invocation bypass | Client phải ở class riêng, inject qua Spring bean |
| Thiếu `spring-boot-starter-aop` | Đã có trong pom.xml STEP-01; verify bằng test |
| `@TimeLimiter` cần `CompletableFuture` | Method return `CompletableFuture<T>` — không dùng `T` trực tiếp |

---

## Coding Rules Checklist

| Rule | Kiểm tra |
|------|---------|
| R10 | `ExternalPricingClient`, `ExternalInventoryClient` — constructor injection |
| R11 | Logger `private static final` |
| R12 | Nếu annotated `@Service` — fields phải final (client dùng `@Component`, cũng nên final) |
| R13 | `PricingRequest`, `PricingResult`, `InventoryRequest`, `InventoryResult` là record |
| R14 | Fallback throw extend `BaseException` — dùng `SystemException` cho service unavailable (không `RuntimeException` raw) |
| R15 | Không `System.out` trong fallback |
| ADR-0012 | Annotation trên client method, KHÔNG trên `ProductCatalogService` |

---

## Acceptance Criteria (Verify)

1. `mvn compile` PASS — `@CircuitBreaker`, `@Retry`, `@TimeLimiter` annotation được resolve.
2. `ExternalPricingClient` và `ExternalInventoryClient` không được annotate trên `ProductCatalogService`.
3. Fallback method tồn tại với đúng signature `(RequestType, Throwable)`.
4. `PricingRequest`, `PricingResult`, `InventoryRequest`, `InventoryResult` là `record` (R13).
5. Actuator `/actuator/health` response chứa `circuitBreakers` section.
6. (Integration test — STEP-09) Mock external service lỗi 10 lần → circuit chuyển `OPEN` → fallback được gọi → verify `SystemException` được throw (GlobalExceptionHandler map sang HTTP 500).
