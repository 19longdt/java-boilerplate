# ADR-0203: Elasticsearch read-only, đồng bộ qua CDC pipeline ngoài

- Status: Accepted
- Date: 2026-06-15
- Deciders: Technical Leader + team

## Context

Search đọc từ Elasticsearch (ADR-0202). Câu hỏi: ai ghi/đồng bộ dữ liệu SQL → ES?
Nếu service tự "ghi SQL xong gọi ES ngay" (dual-write) thì khi ES fail sau khi SQL đã commit → dữ liệu lệch
vĩnh viễn. Đây là cái bẫy kinh điển.

Team **đã có sẵn một CDC pipeline riêng** để đồng bộ dữ liệu sang Elasticsearch.

## Decision

- Template **KHÔNG ghi Elasticsearch**. `persistence.search` là **read-only**.
- Việc index SQL → ES do **CDC pipeline bên ngoài** đảm nhiệm.
- Service chỉ ghi RDBMS (qua `ProductRepository`) và đọc/search ES (qua `ProductSearchRepository`).
- **Không** implement Transactional Outbox trong template (không cần, vì CDC đã lo).

## Consequences

**Tích cực:**
- Loại bỏ dual-write và rủi ro lệch dữ liệu khỏi phạm vi service.
- Service đơn giản hơn: không có logic ghi ES, không outbox.

**Tiêu cực / rủi ro:**
- Dữ liệu ES là **eventual consistent** — có độ trễ so với RDBMS. Read-after-write trên search có thể chưa thấy
  bản ghi vừa tạo → đọc lại bản mới nhất phải dùng read-by-id từ RDBMS.
- Service phụ thuộc CDC pipeline hoạt động đúng (ngoài phạm vi template) → cần monitoring phía CDC.

## Alternatives considered

- **Dual-write (gọi ES sau commit)**: loại vì rủi ro lệch dữ liệu khi ES fail.
- **Transactional Outbox trong service**: loại vì đã có CDC ngoài, thêm outbox là thừa.
