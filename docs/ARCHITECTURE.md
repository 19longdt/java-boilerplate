# Architecture — Java Boilerplate

_Owner: longdt@softdreams.vn · Created: 2026-06-16_

> Tài liệu này mô tả kiến trúc tổng thể của boilerplate. Mọi quyết định thiết kế đều có ADR tương ứng
> tại `docs/ADR/`. Đọc tài liệu này trước khi bắt đầu làm việc với codebase.

---

## 1. Overview

Boilerplate này là nền tảng cho microservice Java 21 / Spring Boot 3 tại EasyPos - SoftDreams. Mục tiêu: đủ
cấu trúc để không phải tranh luận lại về placement mỗi lần bắt đầu service mới, đủ đơn giản để
fresher onboard trong 1 buổi.

**Tech stack chính:**

| Thành phần | Công nghệ |
|-----------|-----------|
| Runtime | Java 21, Spring Boot 3 |
| RDBMS | MSSQL / PostgreSQL (multi-tenant routing) |
| Search | Elasticsearch (read-only, CDC feed) |
| Cache | Redis (tenant-aware key) |
| Messaging | Kafka (inbound consumer + idempotency) |
| Observability | Logstash JSON log + Elastic APM |
| Fault tolerance | Resilience4j Circuit Breaker |

---

## 2. Architecture

### 2.1 Clean Architecture — lý thuyết gốc

**Clean Architecture** (Robert C. Martin, 2012) xây dựng trên một nguyên tắc duy nhất:

> **Dependency Rule**: source code dependency chỉ được hướng vào trong —
> vòng trong không được biết vòng ngoài tồn tại.

```
┌────────────────────────────────────────┐
│  Frameworks & Drivers                  │  ← Web, DB, UI, Devices
│  ┌──────────────────────────────────┐  │
│  │  Interface Adapters              │  │  ← Controllers, Presenters, Gateways
│  │  ┌────────────────────────────┐  │  │
│  │  │  Use Cases (Application)   │  │  │  ← Business rules của application
│  │  │  ┌──────────────────────┐  │  │  │
│  │  │  │  Entities (Domain)   │  │  │  │  ← Enterprise business rules
│  │  │  └──────────────────────┘  │  │  │
│  │  └────────────────────────────┘  │  │
│  └──────────────────────────────────┘  │
└────────────────────────────────────────┘
```

Hệ quả quan trọng: **Domain (Entities) không import bất cứ thứ gì từ outer layer** — không Spring,
không JPA, không HTTP. Điều này giúp business logic test được độc lập với framework và DB.

Repository là **interface** ở domain layer — implementation thật nằm ở outer layer (infrastructure).
Application layer chỉ thấy interface, không biết đang dùng PostgreSQL hay MongoDB.

---

### 2.2 Tại sao không áp dụng thuần túy

Hai hướng cực đoan đều có vấn đề:

**Hướng 1 — DDD/Hexagonal thuần (thêm Use Case interface):**
- Mỗi use case tạo thêm 1 interface (`CreateProductUseCase`) + 1 impl
- Application service duy nhất có 1 impl → interface không mang lại giá trị gì
- Mockito mock concrete class tốt, Spring CGLIB proxy concrete class tốt — không cần interface để test hay AOP
- Kết quả: nhiều file, nhiều indirection, fresher không biết đọc từ đâu

**Hướng 2 — Layered cổ điển (Controller → Service → Repository):**
- Không có ranh giới rõ cho domain exception/model → đặt ở đâu cũng thấy sai
- Repository interface và JPA entity thường trộn vào nhau
- Input channels (REST/gRPC/Kafka) không có tầng rõ ràng → `controller/` chứa đủ thứ

**Vấn đề gốc:** codebase này có nhiều input channel, nhiều persistence backend, nhưng business logic
không phức tạp đến mức cần full DDD. Cần kiến trúc rõ ranh giới nhưng không cần ceremony.

---

### 2.3 Quyết định: Clean Architecture có chọn lọc

Giữ nguyên tắc cốt lõi, bỏ phần ceremony không có ROI:

| Nguyên tắc gốc | Áp dụng? | Ghi chú |
|----------------|----------|---------|
| Dependency Rule (hướng vào trong) | ✅ Giữ | Enforce tự động bằng ArchUnit |
| Domain không import framework | ✅ Giữ | `domain/` là Java thuần, không Spring |
| Repository là interface ở domain | ✅ Giữ | Impl ở `infrastructure/` |
| Use Case interface (input port) | ❌ Bỏ | Service là concrete class — ADR-0102 |
| Domain Entity giàu hành vi | ❌ Bỏ | Logic ở application service, entity là data record |
| Domain exception riêng theo context | ❌ Bỏ | 5 class theo HTTP status, phân biệt bằng `errorCode` — ADR-0103 |

---

### 2.4 Diagram và 4 layer

```
  ┌─────────────────────────────────────────────────────────┐
  │                    presentation                         │
  │    REST controller · gRPC service · Kafka consumer      │
  └───────────────────────┬─────────────────────────────────┘
                          │ gọi
  ┌───────────────────────▼─────────────────────────────────┐
  │                    application                          │
  │    Service · Command · Result · @Transactional          │
  └───────────────────────┬─────────────────────────────────┘
                          │ gọi interface
  ┌───────────────────────▼─────────────────────────────────┐
  │                      domain                             │
  │    Repository interface · Exception · ErrorCode         │
  └─────────────────────────────────────────────────────────┘
                          ▲ implement
  ┌───────────────────────┴─────────────────────────────────┐
  │                  infrastructure                         │
  │    JPA impl · Elasticsearch impl · External client      │
  └─────────────────────────────────────────────────────────┘
```

**Quy tắc phụ thuộc (bất biến — vi phạm sẽ fail build):**

| Layer | Được import | Không được import |
|-------|------------|-------------------|
| `domain` | Java thuần | Spring, JPA, bất kỳ layer nào khác |
| `application` | `domain` | `infrastructure`, `presentation` |
| `infrastructure` | `domain`, Spring, JPA/ES | `application`, `presentation` |
| `presentation` | `application`, `domain` (exception) | `infrastructure` |
| `common` | Java thuần, Spring minimal | `domain`, `application`, `infrastructure` |

> `HttpStatus` chỉ được phép xuất hiện ở `presentation/` — cụ thể là `GlobalExceptionHandler`.
> Exception trong `domain/exception/` không mang HttpStatus (thuần Java).

---

## 3. Package Map

```
com.company.boilerplate/
│
├── presentation/               ← nhận request từ bên ngoài
│   ├── web/                    ← shared dto/ (BaseResponse, PageResponse) + GlobalExceptionHandler
│   │   ├── catalog/            ← ProductController + ProductWebMapper + dto/
│   │   ├── group/              ← ProductGroupController + ProductGroupWebMapper + dto/
│   │   └── unit/               ← ProductUnitController + ProductUnitWebMapper + dto/
│   ├── grpc/                   ← gRPC: Service, Mapper, Stub
│   └── messaging/              ← Kafka: Consumer, Event DTO, EventMapper
│
├── application/                ← điều phối business flow, giữ @Transactional
│   ├── catalog/                ← ProductCatalogService + command/ + result/ + event/
│   ├── group/                  ← ProductGroupService + command/ + result/
│   ├── unit/                   ← ProductUnitService + command/ + result/
│   ├── client/                 ← interface gọi external service + DTO
│   └── idempotency/            ← IdempotencyStore (interface + JDBC impl)
│
├── domain/                     ← contract thuần Java, không import framework
│   ├── exception/              ← BaseException, NotFoundException, BadRequestException,
│   │                              ConflictException, UnprocessableEntityException, SystemException
│   ├── catalog/repository/     ← ProductRepository (write + read-by-id)
│   ├── group/repository/       ← ProductGroupRepository, ProductProductGroupRepository
│   ├── unit/repository/        ← ProductUnitRepository, ProductProductUnitRepository
│   └── search/repository/      ← ProductSearchRepository (read-only, full-text)
│
├── infrastructure/             ← biết JPA, Elasticsearch, JDBC
│   ├── relational/
│   │   ├── catalog/            ← entity/ · jpa/ · adapter/ (ProductJpaEntity, ProductJpaRepository, ProductRelationalRepository)
│   │   ├── group/              ← entity/ · jpa/ · adapter/
│   │   ├── unit/               ← entity/ · jpa/ · adapter/
│   │   ├── routing/            ← TenantReadWriteRoutingDataSource
│   │   └── idempotency/        ← JdbcIdempotencyStore
│   ├── nonrelational/
│   │   └── catalog/
│   │       ├── document/       ← ProductDocument
│   │       └── adapter/        ← ProductEsRepository
│   └── tenant/                 ← TenantContext (ThreadLocal), TenantResolverAdapter
│
├── common/                     ← cross-cutting utilities (dùng ở ≥2 layer, không chứa business logic)
│   ├── util/                   ← Guard (validate input)
│   └── exception/              ← CommonErrorCode, SystemErrorCode
│
└── config/                     ← Spring bean wiring (kết nối các layer)
    ├── relational/             ← DataSourceConfig, JpaConfig, JpaAuditingConfig
    ├── messaging/              ← KafkaConfig
    ├── web/                    ← WebMvcConfig, SecurityConfig
    ├── tenant/                 ← TenantInterceptor, TenantGrpcInterceptor, TenantKafkaInterceptor
    ├── AsyncConfig             ← ioTaskExecutor, cpuTaskExecutor
    ├── RedisConfig             ← tenant-aware cache
    └── ObservabilityConfig     ← Elastic APM, Micrometer
```

**Quy tắc đặt file:**
- `command/`, `result/`, DTO, Mapper nằm **trong** sub-package của bounded context (`catalog/`, `group/`, `unit/`) — không flat ở root
- Shared response wrapper (`BaseResponse`, `PageResponse`) ở `web/dto/` — dùng ở ≥2 domain
- JPA Entity **không** được ra ngoài `infrastructure/` — application và domain không được import entity
- Class vào `common/` khi: không thuộc domain context nào + được dùng ở ≥2 layer + không chứa business logic

---

## 4. Request Flow

### 4.1 REST

```
HTTP Request
  → ProductController                  (presentation/web)
      validate DTO (@Valid)
  → ProductWebMapper.toCommand()       (presentation/web/mapper)
  → ProductCatalogService.create()     (application/catalog)
      Guard.notBlank(), Guard.positive()
      productRepository.existsByComIdAndName()
  → ProductRelationalRepository.save() (infrastructure/relational/catalog/adapter)
      JPA entity ← ProductJpaEntity
  ← ProductResult
  → ProductWebMapper.toResponse()
  ← ResponseEntity<BaseResponse<ProductResponse>>
```

### 4.2 gRPC

```
gRPC Request
  → ProductGrpcService                 (presentation/grpc)
      tenant header extract
  → ProductGrpcMapper.toCommand()
  → ProductCatalogService.*()          (application/catalog)
  ← Result
  → ProductGrpcMapper.toProto()
  ← gRPC Response
```

### 4.3 Kafka

```
Kafka Message
  → TenantKafkaInterceptor             (config/tenant) — extract tenant từ header
  → ProductConsumer                    (presentation/messaging)
  → JdbcIdempotencyStore.isProcessed() (application/idempotency) — skip nếu đã xử lý
  → ProductCatalogService.*()          (application/catalog)
  → JdbcIdempotencyStore.markProcessed()
```

---

## 5. Persistence

### 5.1 Write path — RDBMS

```
application layer
  → ProductRepository (domain interface)
      ↓ implement
  ProductRelationalRepository (infrastructure)
      ↓
  ProductJpaRepository (Spring Data JPA)
      ↓
  TenantReadWriteRoutingDataSource
      ├── MSSQL datasource  (tenant group A)
      └── PostgreSQL datasource (tenant group B)
```

Tenant được resolve từ HTTP header / gRPC metadata / Kafka header qua `TenantInterceptor` → lưu vào
`TenantContext` (ThreadLocal) → `RoutingDataSource` đọc để chọn đúng datasource.

### 5.2 Read/search path — Elasticsearch

```
application layer
  → ProductSearchRepository (domain interface, read-only)
      ↓ implement
  ProductEsRepository (infrastructure/nonrelational/catalog/adapter)
      ↓
  Elasticsearch cluster (chỉ đọc)
```

Elasticsearch **không** được ghi trực tiếp từ service. Dữ liệu được sync qua CDC pipeline bên ngoài.
Xem [ADR-0203](ADR/0203-elasticsearch-readonly.md).

### 5.3 Cache — Redis

Redis được dùng để cache kết quả read-heavy. Key có prefix tenant để tránh data leak giữa tenant.
Cache evict thông qua `ProductCacheEvictEvent` (Spring application event). Xem [ADR-0401](ADR/0401-redis-cache-tenant.md).

---

## 6. Cross-cutting Concerns

### Multi-tenant
Mỗi request mang `X-Tenant-ID` header (REST), metadata key `tenant-id` (gRPC), hoặc Kafka header.
`TenantInterceptor` extract và đặt vào `TenantContext`. `RoutingDataSource` và Redis key đều đọc từ context này.

### Idempotency (Kafka)
`processed_message` table lưu `message_id` đã xử lý. Consumer kiểm tra trước khi gọi service.
PRIMARY KEY constraint trên `message_id` đảm bảo không xử lý trùng ngay cả khi concurrent.

### Circuit Breaker (External REST)
`ExternalPricingClient` và `ExternalInventoryClient` được bọc bằng Resilience4j `@CircuitBreaker`.
Khi circuit open, fallback trả `PricingResult.defaultPricing()` — partial result vẫn ổn cho read enrichment.
Xem [ADR-0302](ADR/0302-circuit-breaker.md).

### Exception → HTTP mapping
`domain/exception/` có 5 class, mỗi class tương ứng một HTTP status family:

| Class | HTTP | Ý nghĩa |
|-------|------|---------|
| `NotFoundException` | 404 | Resource không tồn tại |
| `BadRequestException` | 400 | Input sai format / thiếu field |
| `ConflictException` | 409 | Vi phạm unique constraint / state conflict |
| `UnprocessableEntityException` | 422 | Input đúng nhưng vi phạm business rule |
| `SystemException` | 500 | Lỗi hệ thống không xử lý được |

`GlobalExceptionHandler` (presentation) làm toàn bộ mapping. Domain exception không mang `HttpStatus`.

### Async
`@Async("ioTaskExecutor")` cho network/DB call, `@Async("cpuTaskExecutor")` cho CPU-bound work.
CPU pool size = `availableProcessors + 1`. Virtual thread: bật `spring.threads.virtual.enabled=true` trong `application.yml`.

---

## 7. Rules & References

**Tự động enforce khi build (`mvn verify`):**
- **Checkstyle**: naming, formatting, complexity, magic number, parameter count
- **PMD**: dead code, empty catch, null dereference
- **SpotBugs**: bug patterns
- **ArchUnit R1–R18**: dependency rule, layer boundaries, exception placement, service convention

**Đọc thêm:**
- [`docs/CODING_RULES.md`](CODING_RULES.md) — quy ước code bắt buộc với ví dụ minh họa
- [`docs/ADR/README.md`](ADR/README.md) — toàn bộ quyết định kiến trúc và lý do
- [`docs/DB_TABLE.md`](DB_TABLE.md) — schema database hiện tại
