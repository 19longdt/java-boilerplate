# java-boilerplate

Spring Boot 3 + Java 21 microservice boilerplate — Clean Architecture có chọn lọc,
multi-datasource (MSSQL + PostgreSQL), Elasticsearch read, Redis cache, Kafka, gRPC, Resilience4j.

---

## Quick start

```bash
git clone <repo-url>
cd java-boilerplate

# Build + unit tests + static analysis (không cần infra)
mvn verify

# Chạy ở local (H2 in-memory, security tắt)
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

Build success → `target/java-boilerplate-*.jar`.

---

## Prerequisites

| Thành phần | Version | Ghi chú |
|------------|---------|---------|
| JRE | 21 | G1GC, virtual threads |
| MSSQL Server | 2019+ | 2 instance: primary (write) + secondary (read-only replica) |
| PostgreSQL | 14+ | 2 instance: primary + secondary |
| Redis | 6+ | Cache per tenant |
| Elasticsearch | 8.x | Read-only — đồng bộ qua CDC pipeline ngoài |
| Kafka | 3.x | Topic: `product-events` (cấu hình qua env var) |

Chạy `local` profile: tất cả infra thay bằng H2 in-memory, không cần cài gì thêm.

---

## Config

### 1. Copy example config

```bash
cp deploy/application-prod.yml.example deploy/application-prod.yml
```

### 2. Set environment variables

| Biến | Mô tả |
|------|-------|
| `MSSQL_PRIMARY_URL` | JDBC URL MSSQL primary, ví dụ `jdbc:sqlserver://host:1433;database=mydb` |
| `MSSQL_PRIMARY_USER` | Username MSSQL primary |
| `MSSQL_PRIMARY_PASSWORD` | Password MSSQL primary |
| `MSSQL_SECONDARY_URL` | JDBC URL MSSQL read-only replica |
| `MSSQL_SECONDARY_USER` | Username MSSQL secondary |
| `MSSQL_SECONDARY_PASSWORD` | Password MSSQL secondary |
| `PG_PRIMARY_URL` | JDBC URL PostgreSQL primary |
| `PG_PRIMARY_USER` | Username PG primary |
| `PG_PRIMARY_PASSWORD` | Password PG primary |
| `PG_SECONDARY_URL` | JDBC URL PostgreSQL secondary |
| `PG_SECONDARY_USER` | Username PG secondary |
| `PG_SECONDARY_PASSWORD` | Password PG secondary |
| `REDIS_HOST` | Redis hostname |
| `REDIS_PORT` | Redis port (default 6379) |
| `ES_URIS` | Elasticsearch URI, ví dụ `http://es-host:9200` |
| `KAFKA_BOOTSTRAP_SERVERS` | Kafka bootstrap servers |
| `LOGSTASH_HOST` | Logstash TCP host |
| `LOGSTASH_PORT` | Logstash TCP port |
| `ELASTIC_APM_SERVER_URL` | Elastic APM server URL |
| `JWT_ISSUER_URI` | JWT issuer URI (OAuth2 / Keycloak) |

### 3. Chạy trên Linux

```bash
cp target/java-boilerplate-*.jar /opt/java-boilerplate/
cp deploy/application-prod.yml /opt/java-boilerplate/
cp deploy/start.sh /opt/java-boilerplate/

# Chạy thủ công
cd /opt/java-boilerplate && ./start.sh

# Hoặc cài systemd service
cp deploy/app.service /etc/systemd/system/java-boilerplate.service
systemctl enable --now java-boilerplate
```

### 4. Chạy trên Windows

```bat
copy target\java-boilerplate-*.jar C:\opt\java-boilerplate\
copy deploy\application-prod.yml C:\opt\java-boilerplate\
C:\opt\java-boilerplate\start.bat
```

---

## Đổi tên service

Khi fork boilerplate thành service mới (ví dụ: `inventory-service`):

1. **`pom.xml`**: đổi `<artifactId>java-boilerplate</artifactId>` → `<artifactId>inventory-service</artifactId>`
2. **`pom.xml`**: đổi `<name>` và `<description>`
3. **Package**: đổi `com.company.boilerplate` → `com.company.inventory` (IDE refactor)
4. **`application.yml`**: đổi `spring.application.name: java-boilerplate` → `inventory-service`
5. **`elasticapm.properties`**: đổi `service_name=java-boilerplate` → `inventory-service`

---

## Thêm module mới

Dùng script để clone skeleton từ module `Product`:

```bash
chmod +x scripts/new-module.sh
./scripts/new-module.sh Order order
```

Script tạo cấu trúc đầy đủ: command, result, query, domain model, repository interface,
infrastructure impl, controller.

Hoặc thủ công — theo đúng 6 bước:

1. **Domain model & repository interface** — `domain/{module}/model/` + `domain/{module}/repository/{Module}Repository.java`
2. **Application service** — `application/{module}/{Module}Service.java` + `command/`, `result/`, `query/`
3. **Infrastructure** — `infrastructure/relational/entity/{Module}JpaEntity.java` + `impl/{Module}RelationalRepository.java`
4. **Presentation** — `presentation/web/{Module}Controller.java`
5. **DB migration** — Liquibase changeset trong `src/main/resources/db/changelog/`
6. **Test** — unit test cho service; ArchUnit R1–R17 tự apply, không cần sửa

---

## Thêm kênh input

Chỉ thêm class trong `presentation/` — `application/` và `domain/` **không thay đổi**:

```java
// Thêm REST
@RestController
public class OrderController { ... }

// Thêm gRPC
@GrpcService
public class OrderGrpcService { ... }

// Thêm Kafka consumer
@Component
public class OrderConsumer { ... }
```

---

## Đổi DB persistence

Implement lại interface trong `domain/{module}/repository/`, đăng ký bean mới.
Application service không biết DB thay đổi.

Routing multi-tenant tự động theo `TenantContext` —
xem [ADR-0002](docs/ADR/0002-multi-datasource-routing-tenant.md).

---

## Bật/tắt kênh

```yaml
# application.yml
app.inbound.grpc.enabled: false
app.inbound.messaging.enabled: false
app.security.enabled: false    # local dev — KHÔNG dùng cho production
```

---

## Test

```bash
# Unit tests + static analysis (không cần infra)
mvn test

# Integration tests (cần MSSQL_PRIMARY_URL env var)
export MSSQL_PRIMARY_URL=jdbc:sqlserver://...
mvn verify -P integration-test

# Integration tests khi không có infra — tự động SKIP (không FAIL)
mvn verify -P integration-test   # CircuitBreakerIT luôn chạy (WireMock in-process)
```

Integration tests dùng shared test instances — không dùng Testcontainers
(xem [ADR-0010](docs/ADR/0010-integration-test-shared-instances.md)).

---

## CI

GitHub Actions workflow: `.github/workflows/ci.yml`

Jobs: `compile` → `unit-test` → `checkstyle` → `spotless` → `integration-test` → `coverage` → `package`

Secrets cần set trong GitHub repository:

```
MSSQL_PRIMARY_URL, MSSQL_PRIMARY_USER, MSSQL_PRIMARY_PASSWORD
MSSQL_SECONDARY_URL, MSSQL_SECONDARY_USER, MSSQL_SECONDARY_PASSWORD
PG_PRIMARY_URL, PG_PRIMARY_USER, PG_PRIMARY_PASSWORD
PG_SECONDARY_URL, PG_SECONDARY_USER, PG_SECONDARY_PASSWORD
```

---

## Tài liệu

| Tài liệu | Nội dung |
|----------|---------|
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Clean Architecture + package structure + ADR index |
| [docs/CODING_RULES.md](docs/CODING_RULES.md) | 14 coding rules bắt buộc (R1–R17, Javadoc, formatting, v.v.) |
| [docs/ADR/](docs/ADR/) | Architecture Decision Records 0001–0014 |
| [docs/rules/performance.md](docs/rules/performance.md) | Thread pool, caching, concurrency safety |
| [docs/rules/database-performance.md](docs/rules/database-performance.md) | Index, N+1, bulk insert, HikariCP |
| [docs/rules/fault-tolerance.md](docs/rules/fault-tolerance.md) | Circuit breaker, retry, time limiter |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Definition of Done, PR template, commit convention |
