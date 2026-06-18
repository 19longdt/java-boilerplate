# ADR-0202: Tách repository — write (RDBMS) vs search (Elasticsearch)

- Status: Accepted
- Date: 2026-06-15
- Deciders: Technical Leader + team

## Context

Service vừa cần CRUD/ghi trên RDBMS, vừa cần full-text search trên Elasticsearch. Nếu gộp cả hai vào một
interface repository, abstraction sẽ leaky: kiểu trả về khác nhau, ngữ nghĩa paging/scoring khác, một phần
method là read-only (ES) lẫn với ghi (RDBMS) — vi phạm Interface Segregation Principle.

## Decision

Tách thành **hai interface** trong domain layer (`domain/*/repository/`), đây là dạng **CQRS-lite**:
- `ProductRepository` — write + read-by-id, nằm tại `domain/catalog/repository/`, hiện thực trong `infrastructure.relational`.
- `ProductSearchRepository` — search/filter, **read-only**, nằm tại `domain/search/repository/`, hiện thực trong `infrastructure.search`.

Ràng buộc enforce bằng ArchUnit (ADR-0502):
- R4: Interface repository chỉ định nghĩa ở `domain.*`
- R5: Class hiện thực `ProductRepository` chỉ nằm trong `infrastructure.relational`
- R6: Class hiện thực `ProductSearchRepository` chỉ nằm trong `infrastructure.search`
- R7: `infrastructure.search` không expose method ghi

## Consequences

**Tích cực:**
- Mỗi interface một trách nhiệm rõ ràng (ISP); thay đổi search không ảnh hưởng write path.
- Phản ánh đúng thực tế: write SQL, read/search ES.
- Repository interface nằm trong `domain/` — application service chỉ phụ thuộc domain, không biết infrastructure.

**Tiêu cực:**
- Có hai đường đọc (read-by-id từ SQL, search từ ES) → cần hiểu dữ liệu ES là eventual consistent (ADR-0203).

## Alternatives considered

- **Một repository gộp**: loại vì leaky abstraction, vi phạm ISP.
