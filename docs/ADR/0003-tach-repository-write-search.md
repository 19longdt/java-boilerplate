# ADR-0003: Tách repository — write (RDBMS) vs search (Elasticsearch)

- Status: Accepted
- Date: 2026-06-15
- Deciders: Technical Leader + team

## Context

Service vừa cần CRUD/ghi trên RDBMS, vừa cần full-text search trên Elasticsearch. Nếu gộp cả hai vào một
interface repository, abstraction sẽ leaky: kiểu trả về khác nhau, ngữ nghĩa paging/scoring khác, một phần
method là read-only (ES) lẫn với ghi (RDBMS) — vi phạm Interface Segregation Principle.

## Decision

Tách thành **hai interface** trong package `repository/`, đây là dạng **CQRS-lite**:
- `ProductRepository` — write + read-by-id, hiện thực trên RDBMS (`persistence.relational`).
- `ProductSearchRepository` — search/filter, **read-only**, hiện thực trên Elasticsearch (`persistence.search`).

Ràng buộc enforce bằng ArchUnit (ADR-0011): class hiện thực `ProductRepository` chỉ nằm trong
`persistence.relational`; class hiện thực `ProductSearchRepository` chỉ nằm trong `persistence.search`;
`persistence.search` không expose method ghi.

## Consequences

**Tích cực:**
- Mỗi interface một trách nhiệm rõ ràng (ISP); thay đổi search không ảnh hưởng write path.
- Phản ánh đúng thực tế: write SQL, read/search ES.

**Tiêu cực:**
- Có hai đường đọc (read-by-id từ SQL, search từ ES) → cần hiểu dữ liệu ES là eventual consistent (ADR-0004).

## Alternatives considered

- **Một repository gộp**: loại vì leaky abstraction, vi phạm ISP.
