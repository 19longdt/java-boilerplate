# ADR-0001: Kiến trúc Layered thực dụng, linh hoạt ở Input & Persistence

- Status: Accepted
- Date: 2026-06-15
- Deciders: Technical Leader + team

## Context

Cần một boilerplate làm mẫu microservice cho cả team. Hai thái cực phổ biến:
- **DDD + Hexagonal thuần**: domain model giàu hành vi, ports & adapters ở mọi nơi, mapper nhiều lớp.
  Mạnh cho nghiệp vụ phức tạp nhưng "tax" cao: code nhiều, khó onboard, dễ over-engineer.
- **Layered cổ điển**: Controller → Service → Repository. Đơn giản, dễ đọc, nhưng nếu không có ranh giới
  rõ ràng sẽ khó thay đổi input/output về sau.

Mục tiêu thực tế: tránh phức tạp của Hexagonal, nhưng vẫn giữ khả năng **scale** ở hai chỗ duy nhất quan trọng —
nguồn input (REST/gRPC/MQ) và nơi lưu trữ (MSSQL/PG/ES).

## Decision

Dùng **Layered thực dụng** làm kiến trúc chủ đạo: `api → service → repository(interface) → persistence(impl)`.

- Business logic đặt ở tầng **Service** là chấp nhận được; **không** ép rich domain model, **không** bắt buộc
  Value Object / behavior trong entity. Model được phép "mỏng" (anemic).
- Chỉ trừu tượng hóa (interface + nhiều implementation) tại **2 ranh giới**: **Input** và **Persistence**.
- Phần lõi (Service + model) viết trực tiếp, ưu tiên đơn giản và dễ đọc.
- Package: `api/`, `service/`, `repository/`, `persistence/`, `model/`, `common/`, `config/` — tên trực quan,
  không dùng `domain/port/adapter`.

## Consequences

**Tích cực:**
- Onboard nhanh, code ít, dễ đọc cho dev quen Layered.
- Vẫn thay được input/DB mà không sửa Service (xem ADR-0002, 0003, 0005).

**Tiêu cực / rủi ro:**
- Service có thể phình to nếu logic phức tạp → khuyến nghị (không bắt buộc) tách class logic riêng.
- Anemic model có thể dẫn tới logic rải rác → bù bằng code review + clean code rule.

**Giảm thiểu:** ranh giới được canh giữ bằng ArchUnit (ADR-0011).

## Alternatives considered

- **DDD/Hexagonal thuần**: loại vì over-engineering cho phần lớn module, tax cao.
- **Layered không có abstraction ở biên**: loại vì mất khả năng scale input/persistence.
