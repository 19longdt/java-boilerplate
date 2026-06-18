# STEP-09: Integration Tests + CI Pipeline

## Mục tiêu

Tạo bộ integration test kết nối shared test instances và CI pipeline:
- Integration tests cho multi-datasource routing, idempotency, cache isolation theo tenant
- **Circuit breaker test**: mock external service lỗi → verify fallback + circuit `OPEN`
- `application-test.yml` với shared test instance config + skip mechanism
- GitHub Actions (hoặc GitLab CI) pipeline: lint → test → coverage gate → fat JAR artifact
- **Không Testcontainers, không Docker** (ADR-0010)

---

## ADR ràng buộc

| ADR | Quyết định liên quan |
|-----|---------------------|
| ADR-0010 | Integration test với shared test instances; skip gracefully nếu không có endpoint; cách ly dữ liệu BẮT BUỘC |
| ADR-0011 | ArchUnit R1–R16 phải PASS trong CI; Checkstyle/PMD/SpotBugs fail build khi HIGH severity |

---

## Prerequisite

- STEP-01 đến STEP-08 hoàn thành

---

## Files cần tạo

```
src/test/java/com/company/boilerplate/
├── arch/
│   └── ArchitectureRulesTest.java          ← đã có STEP-01; verify đủ R1–R17
├── application/
│   └── catalog/
│       └── ProductCatalogServiceTest.java  ← đã có STEP-02; có thể bổ sung case
├── presentation/web/
│   └── ProductControllerTest.java          ← đã có STEP-05; bổ sung error cases
└── integration/
    ├── MultiDatasourceRoutingIT.java        ← verify đúng pool theo tenant × readOnly
    ├── IdempotencyIT.java                   ← duplicate message → processed once
    ├── CacheTenantIsolationIT.java          ← tenant A không thấy cache tenant B
    ├── CircuitBreakerIT.java                ← mock external → fallback + OPEN state
    └── BaseIT.java                          ← skip annotation + shared setup

src/test/resources/
└── application-test.yml                    ← shared test instances config + skip conditions

.github/workflows/
└── ci.yml                                  ← GitHub Actions pipeline
```

---

## Chi tiết thực hiện

### application-test.yml + Skip mechanism

```yaml
# Shared test instances — set via CI secrets or local env
app.datasource.mssql.primary.url: ${MSSQL_PRIMARY_URL:}      # blank = skip
app.datasource.postgresql.primary.url: ${PG_PRIMARY_URL:}
app.elasticsearch.uris: ${ES_URIS:}
spring.kafka.bootstrap-servers: ${KAFKA_BOOTSTRAP_SERVERS:}
spring.data.redis.host: ${REDIS_HOST:}

# Data isolation
app.test.run-id: ${TEST_RUN_ID:local-test}   # unique per CI run
app.test.es-index-prefix: product-test-${app.test.run-id}
app.test.kafka-topic-suffix: -${app.test.run-id}
app.test.redis-db: 15                         # dùng database index 15 cho test
```

**`BaseIT`** — kiểm tra env trước khi chạy:
```java
@SpringBootTest(webEnvironment = RANDOM_PORT)
@ActiveProfiles("test")
@TestInstance(PER_CLASS)
public abstract class BaseIT {

    @BeforeAll
    void checkInfrastructure() {
        String mssqlUrl = environment.getProperty("app.datasource.mssql.primary.url", "");
        assumeTrue(!mssqlUrl.isBlank(),
            "Skipping integration test — MSSQL_PRIMARY_URL not configured");
    }
}
```

`assumeTrue` → test skip (không fail) khi không có infra → `mvn verify` vẫn PASS.

### Cách ly dữ liệu (BẮT BUỘC — ADR-0010)

| Infra | Cách ly |
|-------|--------|
| Relational | `@Transactional` + rollback sau mỗi test (`@Rollback`) |
| Elasticsearch | Index riêng theo test-run: `product-test-{runId}`; cleanup `@AfterAll` |
| Kafka | Topic riêng: `product-events-{runId}`; consumer group riêng |
| Redis | Database index 15; `FLUSHDB` sau test class |

### MultiDatasourceRoutingIT

```java
class MultiDatasourceRoutingIT extends BaseIT {

    @Test
    void readOnlyTransaction_routesToSecondaryPool() {
        // Đặt TenantContext.set("mssql")
        // Gọi service method @Transactional(readOnly=true)
        // Verify qua DataSource proxy hoặc HikariCP pool metrics
        // pool-name phải là "mssql-secondary"
    }

    @Test
    void writeTransaction_routesToPrimaryPool() { ... }

    @Test
    void tenantPostgresql_routesToPgPool() { ... }
}
```

Dùng `datasource-proxy` (dependency test scope) để intercept và đếm queries theo connection pool.

### IdempotencyIT

```java
@Test
void duplicateMessage_processedOnlyOnce() {
    String eventId = UUID.randomUUID().toString();
    ProductCreatedEvent event = new ProductCreatedEvent(eventId, ...);

    productConsumer.consume(event);
    productConsumer.consume(event);  // duplicate

    // Verify: productRepository.save() gọi đúng 1 lần
    verify(productRepository, times(1)).save(any());
}
```

### CacheTenantIsolationIT

```java
@Test
void tenantA_cannotSeeTenantBCache() {
    TenantContext.set("mssql");
    ProductResult tenantAResult = productService.getProductById(1);

    TenantContext.set("postgresql");
    ProductResult tenantBResult = productService.getProductById(1);

    // Verify: mỗi tenant gọi DB riêng — không dùng cache của nhau
    verify(productRepository, times(2)).findById(1);
}
```

### CircuitBreakerIT

```java
@Test
void externalServiceFails_circuitOpens_fallbackTriggered() {
    // Dùng WireMock (test scope) mock external service trả 500
    stubFor(post("/pricing").willReturn(serverError()));

    // Gọi 10 lần (vượt sliding-window-size)
    IntStream.range(0, 10).forEach(i -> externalPricingClient.getPricing(...));

    // Verify circuit state = OPEN
    CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("externalPricing");
    assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.OPEN);

    // Verify fallback được gọi (BusinessException 503 cho write, default cho read)
}
```

Dependency test scope: `com.github.tomakehurst:wiremock-jre8` hoặc `wiremock-standalone`.

### CI Pipeline (GitHub Actions)

```yaml
# .github/workflows/ci.yml
name: CI

on: [push, pull_request]

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          java-version: '21'
          distribution: 'temurin'
          cache: maven

      - name: Compile
        run: mvn compile -B

      - name: Unit Tests + ArchUnit
        run: mvn test -B

      - name: Static Analysis (Checkstyle + PMD + SpotBugs)
        run: mvn checkstyle:check pmd:check pmd:cpd-check spotbugs:check -B

      - name: Code Formatting (Spotless)
        run: mvn spotless:check -B

      - name: Integration Tests (skip nếu không có infra)
        run: mvn verify -P integration-test -B
        env:
          MSSQL_PRIMARY_URL: ${{ secrets.MSSQL_PRIMARY_URL }}
          PG_PRIMARY_URL: ${{ secrets.PG_PRIMARY_URL }}
          ES_URIS: ${{ secrets.ES_URIS }}
          KAFKA_BOOTSTRAP_SERVERS: ${{ secrets.KAFKA_BOOTSTRAP_SERVERS }}
          REDIS_HOST: ${{ secrets.REDIS_HOST }}
          TEST_RUN_ID: ${{ github.run_id }}

      - name: Coverage Gate (JaCoCo ≥ 80%)
        run: mvn jacoco:check -B

      - name: Package fat JAR
        run: mvn package -DskipTests -B

      - name: Upload artifact
        uses: actions/upload-artifact@v4
        with:
          name: fat-jar
          path: target/*.jar
```

**Không build Docker image** (ADR-0009).

---

## Coding Rules Checklist

| Rule | Kiểm tra |
|------|---------|
| ArchUnit | Tất cả 17 @ArchTest PASS trong CI |
| ADR-0010 | Tests skip gracefully khi infra không có — không fail CI |
| ADR-0010 | Data isolation: rollback/cleanup sau mỗi test |
| ADR-0009 | CI không có `docker build`, `docker push`, `docker-compose` |
| Checkstyle | Test classes không vi phạm Javadoc public method rule |

---

## Acceptance Criteria (Verify)

1. `mvn test` (unit only) PASS trên máy không có infra.
2. `mvn verify -P integration-test` PASS khi có shared instances, PASS (skip) khi không có.
3. ArchUnit 17 test PASS — vi phạm bất kỳ R1–R17 → build fail.
4. JaCoCo: `application.*` package ≥ 80% line coverage.
5. CI pipeline: push → chạy đủ bước; artifact `target/*.jar` được upload.
6. `CircuitBreakerIT`: sau 10 lần lỗi → `cb.getState() == OPEN` → fallback được gọi.
7. `MultiDatasourceRoutingIT`: `@Transactional(readOnly=true)` → secondary pool được dùng.
8. `IdempotencyIT`: duplicate message → service chỉ xử lý 1 lần.
