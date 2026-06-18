# ADR-0204: Giữ PK `int identity`, bulk insert qua JDBC native

- Status: Accepted
- Date: 2026-06-15
- Deciders: Technical Leader + team

## Context

Schema hiện tại (`docs/DB_TABLE.md`) dùng `int identity` (auto-increment) làm khóa chính trên MSSQL
(tương đương `IDENTITY`/`serial` trên PostgreSQL). Với Hibernate, `GenerationType.IDENTITY` **vô hiệu hóa
JDBC batch insert** (mỗi insert phải round-trip lấy id sinh ra) — ảnh hưởng hiệu năng khi chèn số lượng lớn.

Phương án thay thế là chuyển sang `SEQUENCE`/pooled generator để batch insert được, nhưng phải đổi schema
và chiến lược sinh id trên cả hai DB.

## Decision

- **Giữ nguyên `int identity`** làm PK cho cả MSSQL và PostgreSQL. Đây là quyết định chính thức, KHÔNG đổi
  sang SEQUENCE.
- Chấp nhận hệ quả: Hibernate không gom batch insert. CRUD thông thường vẫn dùng JPA bình thường.
- **Bulk insert (import/đồng bộ số lượng lớn) BẮT BUỘC dùng `JdbcTemplate.batchUpdate` hoặc `INSERT ... SELECT`
  native** — cấm lặp `repository.save()`.
- `hibernate.jdbc.batch_size` + `order_inserts/order_updates` vẫn cấu hình cho batch **update/delete**.

## Consequences

**Tích cực:**
- Giữ schema hiện tại đơn giản, không phải migrate id strategy; nhất quán với hệ thống đang chạy.
- 99% trường hợp CRUD không bị ảnh hưởng.

**Tiêu cực:**
- Luồng nhập liệu lớn phải viết JDBC native thủ công (không qua JPA).
- Dev cần biết giới hạn này để không "lặp save()" cho bulk → ghi rõ trong `docs/rules/database-performance.md`.

## Alternatives considered

- **Đổi sang SEQUENCE/pooled generator**: loại vì phải đổi schema + id strategy hai DB; rủi ro tương thích.
