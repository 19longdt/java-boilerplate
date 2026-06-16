# ADR-0010: Integration test với shared test instances, không Testcontainers

- Status: Accepted
- Date: 2026-06-15
- Deciders: Technical Leader + team

## Context

Triển khai on-prem không dùng Docker (ADR-0009). Testcontainers — lựa chọn phổ biến cho integration test —
yêu cầu Docker daemon trên máy dev/CI. Môi trường không có Docker nên cần chiến lược test khác. Team có thể
cấp các **instance test cài sẵn** (MSSQL/PG/ES/Kafka/Redis) trên server test.

## Decision

- Integration test kết nối tới **shared test instances** cài sẵn trên server test, qua profile `test` +
  config ngoài (`application-test.yml`/env). **Không** dùng Testcontainers/Docker.
- Integration test **skip được** khi endpoint không cấu hình → `mvn verify` vẫn chạy ở máy chưa có hạ tầng.
- **Cách ly dữ liệu BẮT BUỘC** (vì instance dùng chung):
  - Relational: `@Transactional` rollback sau mỗi test, hoặc schema/prefix riêng theo test-run.
  - Elasticsearch: index riêng theo test-run (vd `product-test-{runId}`), xóa sau khi xong.
  - Kafka: topic + consumer group riêng theo test-run.
  - Redis: database index riêng (hoặc key-prefix khi chạy song song nhiều job), flush sau khi xong.

## Consequences

**Tích cực:**
- Không cần Docker ở dev/CI; fidelity cao (DB thật, không phải H2).

**Tiêu cực / rủi ro:**
- Instance dùng chung dễ **flaky** khi nhiều pipeline/dev chạy song song → bắt buộc `runId` unique cho
  ES index / Kafka topic; cân nhắc key-prefix cho Redis (chỉ có 16 db mặc định).
- Test đa-transaction (commit rồi đọc lại) không được rollback cách ly → cần cleanup thủ công / schema riêng.
- Phụ thuộc tính sẵn sàng của server test.

## Alternatives considered

- **Testcontainers**: loại vì yêu cầu Docker (không có trong môi trường).
- **Embedded/in-memory (H2, embedded Kafka/Redis)**: loại vì H2 không khớp đặc thù MSSQL/PG
  (nvarchar, identity, dialect) → fidelity thấp, dễ lọt lỗi.
