# Architecture Decision Records (ADR)

Thư mục này ghi lại các quyết định kiến trúc quan trọng của Java boilerplate.
Mỗi ADR là immutable: khi một quyết định thay đổi, tạo ADR mới với status `Supersedes ADR-XXXX`,
KHÔNG sửa ADR cũ (chỉ đổi status sang `Superseded by ADR-YYYY`).

Format: Nygard-style (Context → Decision → Consequences → Alternatives).

| ADR | Quyết định | Status |
|-----|------------|--------|
| [0001](0001-kien-truc-layered-ranh-gioi-linh-hoat.md) | Kiến trúc Layered thực dụng, linh hoạt ở Input & Persistence (không DDD/Hexagonal thuần) | Accepted |
| [0002](0002-multi-datasource-routing-tenant.md) | Multi-datasource MSSQL + PostgreSQL, routing theo tenant | Accepted |
| [0003](0003-tach-repository-write-search.md) | Tách repository: write (RDBMS) vs search (Elasticsearch) | Accepted |
| [0004](0004-elasticsearch-readonly-cdc-ngoai.md) | Elasticsearch read-only, đồng bộ qua CDC pipeline ngoài | Accepted |
| [0005](0005-dynamic-input-idempotency.md) | Dynamic input (REST/gRPC/MQ) + idempotency bắt buộc cho MQ | Accepted |
| [0006](0006-redis-cache-key-theo-tenant.md) | Redis cache cho logic xử lý, key bắt buộc chứa tenant | Accepted |
| [0007](0007-pk-identity-va-batch-insert.md) | Giữ PK `int identity`, bulk insert qua JDBC native | Accepted |
| [0008](0008-observability-logstash-elastic-apm.md) | Observability mặc định Logstash + Elastic APM, OTel phát triển sau | Accepted |
| [0009](0009-on-premise-khong-docker.md) | Triển khai on-premise bằng fat JAR, không dùng Docker | Accepted |
| [0010](0010-integration-test-shared-instances.md) | Integration test với shared test instances, không Testcontainers | Accepted |
| [0011](0011-enforce-rule-bang-archunit.md) | Enforce ranh giới kiến trúc và coding rules bằng ArchUnit (R1–R16) + Checkstyle/PMD/SpotBugs | Accepted |
| [0012](0012-circuit-breaker-rest-resilience4j.md) | Circuit Breaker cho outbound REST bằng Resilience4j | Accepted |
