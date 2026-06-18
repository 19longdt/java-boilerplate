# Architecture Decision Records (ADR)

This directory records the important architecture decisions for the Java boilerplate.

Format: Nygard-style (`Context -> Decision -> Consequences -> Alternatives`).

| ADR | Decision | Status |
|-----|----------|--------|
| [0001](0001-kien-truc-layered-ranh-gioi-linh-hoat.md) | Layered architecture with selective Clean Architecture boundaries | Accepted |
| [0002](0002-multi-datasource-routing-tenant.md) | Multi-datasource MSSQL + PostgreSQL routing by tenant | Accepted |
| [0003](0003-tach-repository-write-search.md) | Split write repository and search repository | Accepted |
| [0004](0004-elasticsearch-readonly-cdc-ngoai.md) | Elasticsearch is read-only and fed by external CDC | Accepted |
| [0005](0005-dynamic-input-idempotency.md) | Dynamic input adapters and idempotency for MQ | Accepted |
| [0006](0006-redis-cache-key-theo-tenant.md) | Tenant-aware Redis cache keys | Accepted |
| [0007](0007-pk-identity-va-batch-insert.md) | Keep identity PKs and use JDBC/native for batch insert | Accepted |
| [0008](0008-observability-logstash-elastic-apm.md) | Logstash + Elastic APM as default observability stack | Accepted |
| [0010](0010-integration-test-shared-instances.md) | Integration tests use shared instances, not Testcontainers | Accepted |
| [0011](0011-enforce-rule-bang-archunit.md) | Enforce architecture and coding rules with ArchUnit/tooling | Accepted |
| [0012](0012-circuit-breaker-rest-resilience4j.md) | Circuit breaker for outbound REST via Resilience4j | Accepted |
| [0013](0013-service-khong-interface-impl.md) | Application services stay concrete, not interface/impl pairs | Accepted |
| [0014](0014-exception-hierarchy-domain-layer.md) | Exception hierarchy lives in domain layer | Accepted |
