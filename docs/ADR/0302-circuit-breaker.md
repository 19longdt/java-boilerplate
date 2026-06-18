# ADR-0302: Circuit Breaker cho outbound REST bằng Resilience4j

- Status: Accepted
- Date: 2026-06-15
- Deciders: Technical Leader + team

## Context

Service gọi ra ngoài qua REST (payment gateway, inventory, pricing service, v.v.). Khi external service
chậm hoặc lỗi, không có protection thì:
- Thread pool của service bị chiếm hết bởi request đang chờ timeout → **cascade failure**.
- Retry vô hạn khuếch đại tải lên service đã quá tải.
- User chờ đến timeout mới nhận lỗi.

Cần **circuit breaker** để fail fast, **retry** có backoff cho transient error, **time limiter** để
không chờ quá lâu. Thư viện chọn: **Resilience4j** — native Java, không cần Spring Cloud Netflix,
tích hợp tốt với Micrometer/Actuator.

## Decision

### Dependency

```xml
<dependency>
    <groupId>io.github.resilience4j</groupId>
    <artifactId>resilience4j-spring-boot3</artifactId>
</dependency>
<!-- tích hợp Spring AOP — bắt buộc để @CircuitBreaker annotation hoạt động -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-aop</artifactId>
</dependency>
```

---

### Áp dụng cho outbound REST — 3 lớp kết hợp

Mỗi outbound REST call nên có đủ 3 decorator theo thứ tự (ngoài → trong):
`TimeLimiter → CircuitBreaker → Retry`

```java
// api/web/ hoặc common/client/ — outbound adapter gọi external service
@CircuitBreaker(name = "externalPayment", fallbackMethod = "paymentFallback")
@Retry(name = "externalPayment")
@TimeLimiter(name = "externalPayment")
public CompletableFuture<PaymentResult> processPayment(PaymentRequest request) {
    return CompletableFuture.supplyAsync(() -> restClient.post()
        .uri("/payments")
        .body(request)
        .retrieve()
        .body(PaymentResult.class));
}

private CompletableFuture<PaymentResult> paymentFallback(PaymentRequest request, Throwable ex) {
    log.warn("Payment circuit open or timeout, falling back: {}", ex.getMessage());
    // trả kết quả mặc định hoặc throw SystemException cho Service xử lý
    return CompletableFuture.failedFuture(
        new SystemException("PAYMENT_SERVICE_UNAVAILABLE", "Payment service unavailable"));
}
```

> **Vị trí đặt annotation**: trên outbound adapter trong `api/` hoặc `common/client/` — KHÔNG đặt trên
> `service/`. Service không biết gì về circuit breaker; chỉ nhận `SystemException` nếu circuit mở.

---

### Cấu hình mẫu (application.yml)

```yaml
resilience4j:
  circuitbreaker:
    instances:
      externalPayment:
        sliding-window-type: COUNT_BASED
        sliding-window-size: 10           # đánh giá trên 10 lần gọi gần nhất
        failure-rate-threshold: 50        # mở khi ≥ 50% lỗi
        slow-call-rate-threshold: 80      # cũng mở khi ≥ 80% gọi chậm
        slow-call-duration-threshold: 3s
        wait-duration-in-open-state: 30s  # giữ mở 30s rồi thử half-open
        permitted-number-of-calls-in-half-open-state: 5
        automatic-transition-from-open-to-half-open-enabled: true
        record-exceptions:
          - java.io.IOException
          - java.util.concurrent.TimeoutException
          - org.springframework.web.client.HttpServerErrorException
        ignore-exceptions:
          - com.company.boilerplate.domain.exception.BadRequestException        # 400 — input lỗi, không tính failure
          - com.company.boilerplate.domain.exception.NotFoundException          # 404 — không tìm thấy, không tính failure
          - com.company.boilerplate.domain.exception.ConflictException          # 409 — conflict nghiệp vụ, không tính failure
          - com.company.boilerplate.domain.exception.UnprocessableEntityException  # 422 — business rule, không tính failure

  retry:
    instances:
      externalPayment:
        max-attempts: 3
        wait-duration: 500ms
        exponential-backoff-multiplier: 2  # 500ms → 1s → 2s
        retry-exceptions:
          - java.io.IOException
          - java.util.concurrent.TimeoutException
        ignore-exceptions:
          - org.springframework.web.client.HttpClientErrorException  # 4xx không retry

  timelimiter:
    instances:
      externalPayment:
        timeout-duration: 5s
        cancel-running-future: true

  bulkhead:
    instances:
      externalPayment:
        max-concurrent-calls: 20      # tối đa 20 concurrent call tới external service
        max-wait-duration: 100ms
```

> Đặt config theo **instance name** — mỗi external service có instance riêng với ngưỡng phù hợp SLA của nó.
> Không dùng 1 config chung cho tất cả external call.

---

### Quan sát trạng thái circuit (Actuator + Micrometer)

Resilience4j tự expose metrics qua Micrometer → Prometheus/Grafana và health indicator qua Actuator:

```yaml
management:
  health:
    circuitbreakers:
      enabled: true     # /actuator/health hiển thị trạng thái từng circuit
  endpoints:
    web:
      exposure:
        include: health,metrics,circuitbreakers
```

Metric quan trọng: `resilience4j_circuitbreaker_state`, `resilience4j_circuitbreaker_failure_rate`,
`resilience4j_circuitbreaker_calls_total` — alert khi circuit mở.

---

### Khi nào KHÔNG dùng circuit breaker

- **Inbound REST** (Controller nhận request từ client): circuit breaker không phù hợp — dùng rate limiting, timeout, bulkhead.
- **Database call**: HikariCP pool + statement timeout đã đủ; circuit breaker cho DB phức tạp hơn lợi ích.
- **Kafka consume**: MQ đã có retry/DLQ built-in (ADR-0301); circuit breaker không cần.
- **Internal method call** trong cùng service: không có mạng → không cần.

Circuit breaker **chỉ áp dụng cho outbound network call** sang external service qua HTTP/REST.

---

### Fallback strategy

| Tình huống | Fallback phù hợp |
|---|---|
| Circuit mở / timeout | Throw `SystemException` (500) → caller nhận lỗi rõ |
| Non-critical data (ví dụ enrichment) | Trả giá trị mặc định / partial result |
| Cache available | Trả cached result cũ + log warning |
| Idempotent write | Queue lại (async retry sau) |

Không nên silent fallback cho write operation — throw exception để caller biết rõ.

## Consequences

**Tích cực:**
- Fail fast thay vì thread starvation khi external service chậm.
- Retry tự động với backoff xử lý transient error.
- Circuit tự phục hồi (half-open → closed) không cần restart service.
- Trạng thái circuit visible qua Actuator + Micrometer alert.

**Tiêu cực / rủi ro:**
- `@TimeLimiter` yêu cầu method return `CompletableFuture` — method sync phải wrap thêm.
- Cần tuning ngưỡng phù hợp từng external service; default sai có thể mở circuit sai.
- `spring-boot-starter-aop` phải có trong classpath; annotation không hoạt động nếu thiếu.
- Circuit breaker annotation KHÔNG hoạt động khi gọi internal (self-invocation) — phải gọi qua Spring proxy.

## Alternatives considered

- **Spring Cloud Circuit Breaker (Hystrix)**: deprecated, Netflix đã archive.
- **Spring Cloud Resilience4j**: wrapper thêm abstraction — không cần thiết cho single-service; dùng `resilience4j-spring-boot3` trực tiếp gọn hơn.
- **Manual try-catch + timeout**: không có tự-phục hồi, không có metric, không scale.
