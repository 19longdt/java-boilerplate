# ADR-0001: Clean Architecture có chọn lọc — presentation / application / domain / infrastructure

- Status: Accepted
- Date: 2026-06-16
- Deciders: Technical Leader + team

## Context

Cần một boilerplate làm mẫu microservice cho cả team. Hai thái cực phổ biến:
- **DDD + Hexagonal thuần**: domain model giàu hành vi, ports & adapters, Use Case interface khắp nơi.
  Mạnh cho nghiệp vụ phức tạp nhưng "tax" cao: nhiều boilerplate, khó onboard, dễ over-engineer.
- **Layered cổ điển**: Controller → Service → Repository. Đơn giản, dễ đọc, nhưng không có ranh giới
  rõ ràng → khó thay đổi input/output, exception placement mơ hồ.

Sau khi xây dựng boilerplate, codebase tích lũy các đặc điểm Clean Architecture tự nhiên:
- Input channels (REST/gRPC/MQ) gom thành adapter layer → cần tên phản ánh đúng vai trò đó
- Repository interface tách khỏi implementation → dependency inversion tại biên output
- Command/Query/Result là contract types của application layer, không phải service utils
- Domain exception + domain model cần một domain layer rõ ràng để "sống đúng chỗ"

Gọi là "Layered" khi thực chất là Clean Architecture gây confused khi onboard và tạo placement ambiguity.

## Decision

Dùng **Clean Architecture có chọn lọc** làm kiến trúc chủ đạo — 4 layer rõ ràng, không thêm Use Case interface.

### Cấu trúc package

```
com.company.boilerplate/
├── presentation/         ← input adapters (REST controller, gRPC, Kafka consumer)
│   ├── web/dto/
│   ├── grpc/
│   └── messaging/dto/
│
├── application/          ← orchestration / use case (business flow, @Transactional)
│   ├── catalog/
│   │   ├── ProductCatalogService.java
│   │   ├── command/      ← CreateProductCommand, UpdateProductCommand
│   │   ├── result/       ← ProductResult, ProductSummaryResult, ProductLightResult
│   │   └── event/        ← ProductCacheEvictEvent
│   ├── group/
│   │   ├── ProductGroupService.java
│   │   ├── command/      ← CreateGroupCommand, AssignProductsCommand
│   │   └── result/       ← ProductGroupResult
│   └── unit/
│       ├── ProductUnitService.java
│       ├── command/      ← SaveProductUnitCommand, SaveProductProductUnitCommand
│       └── result/       ← ProductUnitResult, ProductProductUnitResult
│
├── domain/               ← innermost layer: ports + exception hierarchy (thuần Java)
│   ├── exception/        ← BaseException (abstract), NotFoundException, BadRequestException,
│   │                        ConflictException, UnprocessableEntityException, SystemException
│   │                        KHÔNG mang HttpStatus — mapping ở GlobalExceptionHandler (presentation)
│   ├── catalog/
│   │   └── repository/   ← ProductRepository
│   ├── group/
│   │   └── repository/   ← ProductGroupRepository, ProductProductGroupRepository
│   ├── unit/
│   │   └── repository/   ← ProductUnitRepository, ProductProductUnitRepository
│   └── search/
│       └── repository/   ← ProductSearchRepository (read-only port)
│
├── infrastructure/       ← output adapters (JPA, Elasticsearch, external clients)
│   ├── relational/
│   │   ├── entity/       ← JPA entities (không ra ngoài infrastructure)
│   │   └── routing/      ← multi-datasource routing
│   └── search/
│       └── document/     ← ES document classes
│
├── common/               ← framework cross-cutting utilities (không chứa exception)
│
└── config/               ← Spring bean wiring, DataSource, Security, Redis, ...
```

### Dependency Rule (bất biến — enforce bằng ArchUnit)

```
presentation → application → domain
                                ↑
infrastructure ─────────────────
```

- **domain**: KHÔNG import Spring, JPA, framework, hay layer nào khác. Chỉ Java thuần. Exception hierarchy (`domain/exception/`) cũng thuần Java — không mang `HttpStatus`.
- **application**: import domain (repository interfaces, model, exception). KHÔNG import infrastructure hay presentation.
- **infrastructure**: implement domain repository interfaces. Biết JPA, ES, JDBC.
- **presentation**: gọi application services. `GlobalExceptionHandler` map `domain/exception/*` → HTTP status code.
- **common**: framework cross-cutting utilities — không chứa exception (exception đã chuyển vào `domain/exception/`).

### Command/Result tổ chức theo bounded context, không flat

`command/` và `result/` nằm **trong** sub-package của bounded context (`catalog/`, `group/`, `unit/`),
không flat ở root `application/`:

```
# KHÔNG dùng (flat — khó navigate khi nhiều context)
application/command/CreateProductCommand.java
application/result/ProductResult.java

# ĐÚNG (by bounded context)
application/catalog/command/CreateProductCommand.java
application/catalog/result/ProductResult.java
application/group/command/CreateGroupCommand.java
```

Lý do: service, command, và result của cùng một context đi cùng nhau → IDE navigation, search, và
code review tập trung vào 1 folder thay vì nhảy giữa 3 package riêng biệt.

### Quy tắc đặt code vào `common/`

`common/` là package cross-cutting dùng được ở mọi layer, nhưng **không phải dumping ground**.
Một class được đặt vào `common/` khi thỏa **cả 3 điều kiện**:

1. **Không thuộc domain context nào** — không mang business concept (không phải domain enum, domain value object, ...)
2. **Được dùng bởi ít nhất 2 layer khác nhau** — nếu chỉ 1 layer dùng thì nó thuộc layer đó
3. **Không mang business logic** — chỉ là utility thuần (format, convert, parse)

**Được đặt vào `common/`:**
```
common/StringUtils.java          ← pure Java, dùng ở nhiều layer
common/DateTimeUtils.java        ← pure Java, dùng ở nhiều layer
common/SortDirection.java        ← enum kỹ thuật (ASC/DESC), không phải domain concept
```

**KHÔNG đặt vào `common/`:**
```
# Spring-aware helper → config/ hoặc layer tương ứng
config/SecurityUtils.java                      ← biết SecurityContext
presentation/web/RequestUtils.java             ← parse HttpServletRequest

# Domain concept → domain/{context}/model/ hoặc domain/{context}/
domain/catalog/model/ProductStatus.java        ← business enum của catalog (nếu có)
```

**Smell test:** nếu class trong `common/` import từ một layer cụ thể (`domain`, `application`, Spring annotation)
→ nó không thuộc `common/`, đặt sai chỗ.

### Quyết định có chọn lọc — KHÔNG thêm

**KHÔNG tạo Use Case interface** (input port): application service viết concrete class.
Lý do: service chỉ có 1 implementation, Spring CGLIB proxy concrete class tốt, tránh ceremony — xem ADR-0013.

### Chỉ trừu tượng hóa tại 2 biên thật sự cần thiết

- **Input**: nhiều kênh (REST/gRPC/MQ) → mỗi kênh là 1 presentation adapter; service không biết kênh nào gọi
- **Output**: nhiều persistence backend (MSSQL/PG/ES) → repository interface (domain) + implementation (infrastructure); application chỉ thấy interface

## Consequences

**Tích cực:**
- Package name phản ánh đúng vai trò: presentation (nhận input), application (orchestrate), domain (contract thuần), infrastructure (storage detail)
- Exception hierarchy sống ở `domain/exception/` — thuần Java, không import Spring, domain layer thực sự không phụ thuộc framework
- `HttpStatus` mapping tập trung tại `GlobalExceptionHandler` — một chỗ duy nhất để thay đổi HTTP response behavior
- Domain model (enum) sống đúng chỗ trong `domain/{context}/model/`
- Dependency Rule enforce được bằng ArchUnit — vi phạm bị bắt ở CI
- Onboard dev mới: tên package tự giải thích vai trò, không cần đọc docs mới hiểu

**Tiêu cực / rủi ro:**
- Dev quen "Layered" cần làm quen với tên `domain/`, `infrastructure/`, `presentation/`
- Không `catch` theo domain exception type cụ thể — phải dùng `errorCode` để phân biệt case trong cùng HTTP status
- Service có thể phình to nếu logic phức tạp → khuyến nghị tách class (ADR-0013, CODING_RULES §7.6)

**Giảm thiểu:** Dependency Rule enforce bằng ArchUnit (ADR-0011). Service split enforce bằng R17.

## Alternatives considered

- **DDD/Hexagonal thuần (thêm Use Case interface)**: loại — ceremony không lợi ích cho codebase 1-impl (xem ADR-0013)
- **Layered cổ điển**: loại — không có layer rõ ràng cho domain exception/model, confuse adapter grouping
- **Đổi tên nửa vời** (giữ `service/`, `api/`, chỉ fix exception placement): loại — vẫn mơ hồ

## Liên quan

- ADR-0003 (tách write/search repository — vẫn áp dụng, đổi path: domain/*/repository)
- ADR-0011 (ArchUnit rules — R14 update path BaseException sang domain.exception)
- ADR-0013 (không dùng Use Case interface — quyết định giữ nguyên)
- ADR-0014 (exception hierarchy theo HTTP status — chi tiết thiết kế và lý do tách HttpStatus)
