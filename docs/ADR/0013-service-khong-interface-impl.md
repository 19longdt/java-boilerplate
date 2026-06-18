# ADR-0013: Application service viết concrete, không tách interface/impl; xử lý phức tạp bằng tách service

- Status: Accepted
- Date: 2026-06-16
- Deciders: Technical Leader + team

## Context

ADR-0001 đã chốt Clean Architecture có chọn lọc và **chỉ** trừu tượng hóa (interface + nhiều impl) tại 2 ranh giới:
Input (presentation) và Output (domain repository ← infrastructure). Phát sinh câu hỏi lặp lại khi onboard:
*"Application service nên viết thành cặp `XxxService` (interface) + `XxxServiceImpl` (impl) cho chuẩn không?
Với module phức tạp, một service cung cấp rất nhiều function thì có nên tách interface không?"*

Cần một quyết định dứt khoát, có lý do, để tránh mỗi dev làm một kiểu và tránh phủ interface đại trà.

Các lý do thường được nêu để thêm interface cho application service — và đánh giá:

| Lý do nêu ra | Đánh giá |
|--------------|----------|
| "Cần interface để mock khi unit test" | **Sai.** Mockito mock concrete class tốt (ByteBuddy subclassing). Application service được test trực tiếp; thứ cần mock là `Repository` trong `domain/` (vốn đã là interface). |
| "Spring AOP / `@Transactional` cần interface" | **Sai.** Spring Boot 2.0+ mặc định CGLIB, proxy concrete class bình thường. |
| "Future-proof, sau này dễ swap implementation" | **YAGNI.** Khi thật sự có impl thứ 2, "Extract Interface" là refactor 1-click của IDE. |
| "Một service nhiều function quá → thêm interface cho gọn" | **Nhầm vấn đề.** Nhiều function là tín hiệu vi phạm SRP → cần **tách service**, không phải thêm interface (thêm interface chỉ tạo god-interface). |

## Decision

**Application service viết trực tiếp dưới dạng concrete class, KHÔNG tạo cặp interface/impl mặc định.**

- Cấm pattern `XxxService` (interface 1 dòng) + `XxxServiceImpl` khi chỉ có **một** implementation.
  Suffix `Impl` cho service là code smell trong codebase này.
- Số lượng method nhiều **không** phải lý do thêm interface. Khi service phình to → **tách service**
  theo SRP (ví dụ chuẩn: `ProductCatalogService`, `ProductGroupService`, `ProductUnitService` —
  mỗi bounded context một service), dùng facade điều phối nếu cần.

**Interface trên application service chỉ được thêm khi rơi vào MỘT trong 3 trigger thật sự:**
1. **Nhiều implementation thật** — strategy, swap vendor, A/B, hoặc cần một fake không phải mock.
2. **Published contract qua ranh giới module** — khi tách multi-module Maven, module này expose API
   cho module khác và muốn giấu impl.
3. **Phá vòng lặp dependency** — đặt interface ở package thấp hơn để cắt cycle.

Khi đã có trigger và interface tồn tại: nếu interface to, áp **Interface Segregation (ISP)** — chia
theo nhu cầu client (ví dụ `ProductReader` / `ProductWriter`), KHÔNG để một interface khổng lồ.

> Đối chiếu: `Repository` trong `domain/` LÀ interface vì có **2 implementation thật**
> (`infrastructure.relational` + `infrastructure.search`) — đúng trigger #1.
> Application service không có trigger đó nên giữ concrete.

## Consequences

**Tích cực:**
- Ít file, ít indirection; "Go to definition" nhảy thẳng vào logic thay vì interface rỗng.
- Onboard nhanh, đọc code thẳng từ `presentation/` → `application/` → `domain/`.
- Buộc xử lý complexity đúng cách (tách service theo SRP) thay vì giấu sau god-interface.

**Tiêu cực / rủi ro:**
- Khi thật sự cần impl thứ 2, phải làm bước "Extract Interface" — chấp nhận vì đó là refactor rẻ và
  chỉ xảy ra khi có nhu cầu thật.
- Dev quen pattern interface/impl có thể phản xạ tạo `...Impl` → chặn bằng code review.

**Giảm thiểu:** quy ước ghi trong CODING_RULES.md (§7); reviewer từ chối PR tạo `...ServiceImpl` 1-impl.

## Alternatives considered

- **Interface/impl cho mọi application service (mặc định):** loại — indirection thừa, không đổi lấy lợi ích
  test/AOP nào (xem bảng ở Context), và không giải quyết được complexity (chỉ dời nó sang interface).
- **Thêm interface khi service "đủ lớn":** loại — ngưỡng mơ hồ, và sai hướng: lớn thì tách service,
  không phải bọc interface.
- **Thêm Use Case interface (`application/port/in/`):** loại — ceremony không có lợi khi 1 impl.
  Clean Architecture có chọn lọc (ADR-0001) đã quyết định bỏ Use Case interface.

## Liên quan

- ADR-0001 (Clean Architecture có chọn lọc — chỉ abstraction tại domain repository)
- ADR-0003 (tách Repository write/search — ví dụ trigger #1 chính đáng cho interface)
- ADR-0011 (enforce bằng ArchUnit R17 + code review)
