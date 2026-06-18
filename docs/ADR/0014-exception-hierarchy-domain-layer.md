# ADR-0014: Exception hierarchy theo HTTP status — sống ở domain, không mang HttpStatus

- Status: Accepted
- Date: 2026-06-16
- Deciders: Technical Leader + team

## Context

ADR-0001 ban đầu đặt `BaseException`, `BusinessException`, `SystemException` ở `common/exception/`
và các domain exception cụ thể (ProductNotFoundException, GroupCyclicReferenceException, ...) cũng ở
`common/exception/`. Phát sinh hai vấn đề khi review:

**Vấn đề 1 — Quá nhiều class, không thêm giá trị:**
Mỗi domain violation tạo một class riêng (`ProductNotFoundException`, `GroupCyclicReferenceException`, ...).
Caller không `catch` theo type — chỉ cần biết HTTP status và `errorCode`. Tạo class riêng chỉ để đặt tên
là ceremony thừa.

**Vấn đề 2 — `BaseException` mang `HttpStatus` (Spring type) → domain không thuần:**
`BaseException` import `org.springframework.http.HttpStatus`. Nếu exception sống ở `domain/`, domain
layer gián tiếp biết HTTP — vi phạm rule "domain không import Spring/framework". Nếu để ở `common/`
để tránh vi phạm, lại không phản ánh đúng vai trò (exception là contract của domain, không phải
framework utility).

## Decision

### 1. Exception hierarchy theo HTTP status, sống ở `domain/exception/`

```
domain/exception/
  BaseException (abstract)          ← errorCode + message, KHÔNG có HttpStatus
  NotFoundException                 ← 404-class errors
  BadRequestException               ← 400-class errors
  ConflictException                 ← 409-class errors
  UnprocessableEntityException      ← 422-class errors
  SystemException                   ← 500-class errors
```

`common/exception/` bị **xoá** — không còn `BusinessException`, không còn domain exception nào ở đó.

### 2. `HttpStatus` chỉ xuất hiện ở `presentation/` — GlobalExceptionHandler làm toàn bộ mapping

```java
// presentation/web/GlobalExceptionHandler.java
@ExceptionHandler(NotFoundException.class)
ResponseEntity<?> handle(NotFoundException ex) → 404

@ExceptionHandler(BadRequestException.class)
ResponseEntity<?> handle(BadRequestException ex) → 400

@ExceptionHandler(ConflictException.class)
ResponseEntity<?> handle(ConflictException ex) → 409

@ExceptionHandler(UnprocessableEntityException.class)
ResponseEntity<?> handle(UnprocessableEntityException ex) → 422

@ExceptionHandler(SystemException.class)
ResponseEntity<?> handle(SystemException ex) → 500
```

`domain/exception/BaseException` chỉ mang `errorCode` + `message` — thuần Java, không import Spring.

### 3. Không tạo exception riêng theo domain context

Không có `ProductNotFoundException`, `GroupCyclicReferenceException`, ... Throw thẳng:

```java
throw new NotFoundException("PRODUCT_NOT_FOUND", "Product id=%d not found".formatted(id));
throw new ConflictException("GROUP_CYCLIC_REFERENCE",
    "Moving group %d under %d would create a cycle".formatted(src, tgt));
throw new UnprocessableEntityException("INVALID_LIFECYCLE_TRANSITION",
    "Cannot transition product from %s to %s".formatted(current, target));
```

`errorCode` là contract ổn định với client — đủ để phân biệt case mà không cần class riêng.

### 4. Response structure: `data` field carry detail khi cần

Trường hợp lỗi cần trả về payload chi tiết (ví dụ: row errors của import validation):
- Service trả `Result` chứa errors thay vì throw exception mang List
- `GlobalExceptionHandler` hoặc controller đọc result và trả 400 với `data` là error list
- `ImportValidationException` bị xoá — không cần exception carry payload

```
Response 200: { data: null/[], errorCode: null, message: "OK" }
Response 400: { data: [rowErrors], errorCode: "IMPORT_VALIDATION_FAILED", message: "..." }
```

### 5. Lý do giữ 422 riêng (không fold vào 400)

- `400 BadRequest` = input sai format hoặc thiếu field (validation layer, trước khi vào service)
- `422 UnprocessableEntity` = input đúng nhưng vi phạm business rule (trong service/domain logic)

Frontend có thể handle hai trường hợp với UX khác nhau. `errorCode` vẫn đủ để phân biệt chi tiết.

## Consequences

**Tích cực:**
- `domain/` thuần Java — không import Spring, test không cần Spring context
- Xoá ~7 domain exception class + `BusinessException` + `common/exception/` package
- Onboard nhanh: 5 class exception, mapping rõ ràng 1-1 với HTTP status
- `errorCode` là contract ổn định, không bị break khi rename class

**Tiêu cực / rủi ro:**
- Không `catch (ProductNotFoundException e)` được — phải catch `NotFoundException` và kiểm `errorCode`
  nếu cần phân biệt. Trong codebase này không có use case catch theo domain type, chấp nhận được.
- `GlobalExceptionHandler` phình to nếu cần xử lý khác nhau cho nhiều `errorCode` trong cùng status —
  tách handler method hoặc dùng dispatch map khi đến ngưỡng đó.

**Giảm thiểu:** ArchUnit R14 update: mọi class tên `*Exception` phải extend `BaseException`
(path mới: `domain.exception.BaseException`).

## Alternatives considered

- **Giữ `HttpStatus` trong `BaseException` ở `common/`**: loại — domain gián tiếp biết HTTP qua common/,
  vi phạm spirit của Dependency Rule dù không vi phạm letter (common/ dùng được ở mọi layer).
- **Exception riêng theo domain context** (`domain/catalog/exception/`, ...): loại — quá nhiều class,
  không thêm giá trị khi caller chỉ cần errorCode + HTTP status.
- **Exception riêng theo use case**: loại — ceremony cực cao, user đã reject.

## Liên quan

- ADR-0001 (Clean Architecture — cập nhật package structure: domain/exception/ thay common/exception/)
- ADR-0011 (ArchUnit R14 — update path BaseException sang domain.exception)
