# Architecture Decision Records (ADR)

Ghi lại các quyết định kiến trúc quan trọng của Java Boilerplate.

Format: Nygard-style (`Context → Decision → Consequences → Alternatives`).

Số ADR được tổ chức theo nhóm: `01xx` Kiến trúc · `02xx` Persistence · `03xx` Input & Reliability · `04xx` Cross-cutting · `05xx` Quality.

---

## Kiến trúc tổng thể

| ADR | Quyết định | Status |
|-----|-----------|--------|
| [0101](0101-clean-architecture.md) | Clean Architecture có chọn lọc — 4 layer, không Use Case interface | Accepted |
| [0102](0102-service-concrete.md) | Application service viết concrete, không tách interface/impl | Accepted |
| [0103](0103-exception-hierarchy.md) | Exception hierarchy theo HTTP status, sống ở domain layer | Accepted |

## Persistence

| ADR | Quyết định | Status |
|-----|-----------|--------|
| [0201](0201-multi-datasource-routing.md) | Multi-datasource MSSQL + PostgreSQL routing theo tenant | Accepted |
| [0202](0202-tach-write-search.md) | Tách write repository (RDBMS) và search repository (ES) | Accepted |
| [0203](0203-elasticsearch-readonly.md) | Elasticsearch read-only, sync qua CDC pipeline bên ngoài | Accepted |
| [0204](0204-pk-identity-batch.md) | Giữ identity PK, dùng JDBC native cho batch insert | Accepted |
| [0205](0205-mapstruct-mapping-rules.md) | MapStruct mapping rules cho infrastructure adapter | Accepted |

## Input Channels & Reliability

| ADR | Quyết định | Status |
|-----|-----------|--------|
| [0301](0301-dynamic-input-idempotency.md) | Dynamic input adapters (REST/gRPC/MQ) + idempotency cho Kafka | Accepted |
| [0302](0302-circuit-breaker.md) | Circuit breaker cho outbound REST qua Resilience4j | Accepted |

## Cross-cutting Infrastructure

| ADR | Quyết định | Status |
|-----|-----------|--------|
| [0401](0401-redis-cache-tenant.md) | Redis cache key có prefix tenant, tránh data leak | Accepted |
| [0402](0402-observability.md) | Logstash JSON log + Elastic APM làm observability stack mặc định | Accepted |

## Quality & Testing

| ADR | Quyết định | Status |
|-----|-----------|--------|
| [0501](0501-integration-test.md) | Integration test dùng shared instances, không dùng Testcontainers | Accepted |
| [0502](0502-archunit-enforce.md) | Enforce kiến trúc và coding rules bằng ArchUnit + Checkstyle/PMD/SpotBugs | Accepted |
