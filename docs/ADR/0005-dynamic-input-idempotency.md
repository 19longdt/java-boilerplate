# ADR-0005: Dynamic input (REST/gRPC/MQ) + idempotency bắt buộc cho MQ

- Status: Accepted
- Date: 2026-06-15
- Deciders: Technical Leader + team

## Context

Cùng một nghiệp vụ cần expose qua nhiều kênh: REST, gRPC, và Message Queue. Yêu cầu: thêm/bớt một kênh
không được sửa business logic. Ngoài ra MQ là **at-least-once** → consumer sẽ nhận message trùng.

## Decision

- Mỗi kênh là một lớp mỏng trong `presentation/` (`...Controller`, `...GrpcService`, `...Consumer`), chỉ
  parse/validate/map rồi gọi **cùng một application service**.
- Mỗi kênh có contract riêng (JSON DTO / proto message / event schema) và **map về cùng một Command type**
  của application service (vd `CreateProductCommand`). **KHÔNG share DTO** giữa các kênh.
- Bật/tắt từng kênh qua property (`app.inbound.grpc.enabled`, `app.inbound.messaging.enabled`).
- **Idempotency bắt buộc** cho MQ consumer: bảng `processed_message` (idempotency key + trạng thái),
  check-then-process trong cùng transaction; message trùng thì bỏ qua. Có **DLQ** + retry/backoff.
- REST cho thao tác ghi: hỗ trợ header `Idempotency-Key` (khuyến nghị).

## Consequences

**Tích cực:**
- Thêm kênh input = thêm 1 class trong `presentation/`, không đụng `application/`.
- Consumer an toàn trước message trùng/replay.

**Tiêu cực:**
- Nhiều mapper (mỗi kênh một bộ) → chấp nhận để đổi lấy decoupling.
- Cần lưu trữ idempotency key (TTL/cleanup) → thêm một bảng vận hành.

## Alternatives considered

- **Share DTO giữa các kênh**: loại vì đổi REST DTO trong `presentation/web/dto/` kéo theo gRPC/MQ.
- **Không idempotency, dựa vào exactly-once của broker**: loại vì exactly-once khó đảm bảo end-to-end.
