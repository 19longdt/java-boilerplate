# CODING_RULES.md

> Tài liệu này là quy ước coding BẮT BUỘC cho mọi dev khi làm việc với boilerplate.
> Mỗi rule ghi rõ **công cụ enforce tự động** (Checkstyle / PMD / SpotBugs / ArchUnit) hoặc
> **code review** khi không thể tự động hóa.
> Ví dụ minh họa lấy trực tiếp từ module `Product` của project.

---

## Mục lục

1. [Naming Convention](#1-naming-convention)
2. [Functions](#2-functions)
3. [Comments — Class & Function](#3-comments--class--function)
4. [Formatting](#4-formatting)
5. [Error Handling](#5-error-handling)
6. [Logging](#6-logging)
7. [Class Design & SOLID](#7-class-design--solid)
8. [Objects vs Data Structures](#8-objects-vs-data-structures)
9. [Java 21 Features](#9-java-21-features)
10. [Architecture Rules R1–R18](#10-architecture-rules-r1r18)
11. [Performance & Concurrency](#11-performance--concurrency)
12. [Database Performance](#12-database-performance)
13. [MapStruct in Infrastructure](#13-mapstruct-in-infrastructure)
14. [Fault Tolerance & Circuit Breaker](#14-fault-tolerance--circuit-breaker)
15. [Boy Scout Rule & PR Checklist](#15-boy-scout-rule--pr-checklist)

---

## 1. Naming Convention

> **Enforce:** Checkstyle (`TypeName`, `MethodName`, `LocalVariableName`, `ConstantName`)

### 1.1 Bảng quy ước

| Phần tử | Convention | Ví dụ |
|---------|-----------|-------|
| Package | `lowercase.dot` | `com.company.boilerplate.application.catalog` |
| Class / Interface | `PascalCase` — danh từ | `ProductCatalogService`, `ProductRepository` |
| Method | `camelCase` — động từ | `createProduct()`, `findById()` |
| Variable | `camelCase` | `productResult`, `tenantId` |
| Constant | `SCREAMING_SNAKE` | `MAX_DEPTH`, `APPROVAL_THRESHOLD` |
| Boolean | prefix `is/has/should/can` | `isActive`, `hasApproval`, `canTransition` |
| Enum | `PascalCase`, value `SCREAMING_SNAKE` | `LifecycleState.ACTIVE` |
| Record | `PascalCase` + suffix rõ vai trò | `CreateProductCommand`, `ProductResult` |

### 1.2 Ubiquitous Language — dùng ngôn ngữ domain

Tên phải đến từ **ngôn ngữ domain** của Product, không phải ngôn ngữ kỹ thuật.

```java
// BAD — ngôn ngữ kỹ thuật, mơ hồ
class DataProcessor { void handleItem(Map<String, Object> data) { ... } }
class ProductManager { void processData(Object obj) { ... } }

// GOOD — ngôn ngữ domain rõ ràng
class ProductCatalogService { void changeLifecycle(ChangeLifecycleCommand cmd) { ... } }
class ProductPricingService { void updateBasePrice(UpdateBasePriceCommand cmd) { ... } }
```

**Cấm tên:** `Manager`, `Processor`, `Data`, `Info`, `Helper`, `handleItem`, `processData`.

### 1.3 Pick one word per concept

Chọn **một** từ cho mỗi concept và dùng nhất quán toàn codebase:

| Concept | Dùng | Cấm |
|---------|------|-----|
| Lấy dữ liệu (có thể null) | `find` | `get`, `fetch`, `retrieve`, `load` |
| Lấy dữ liệu (chắc chắn tồn tại, throw nếu không) | `get` | `find`, `fetch` |
| Tạo mới | `create` | `make`, `build`, `generate`, `add` |
| Cập nhật | `update` | `modify`, `change`, `edit`, `set` |
| Xóa | `delete` | `remove`, `drop`, `destroy` |
| Input class | `...Controller` / `...GrpcService` / `...Consumer` | `...Handler`, `...Processor` |

### 1.4 Class suffix theo kiến trúc (ArchUnit R8 enforce)

| Layer | Suffix bắt buộc | Ví dụ |
|-------|----------------|-------|
| REST | `Controller` | `ProductController` |
| gRPC | `GrpcService` | `ProductGrpcService` |
| Kafka | `Consumer` | `ProductConsumer` |
| Service | `Service` | `ProductCatalogService` |
| Repository interface | `Repository` | `ProductRepository` |
| Exception | `Exception` | `ProductNotFoundException` |
| Command/Query/Result/Event | Suffix chính xác | `CreateProductCommand` |

---

## 2. Functions

> **Enforce:** PMD (`CyclomaticComplexity`, `TooManyMethods`), Checkstyle (`MethodLength`)

### 2.1 Làm một việc — Small & Focused

Method phải làm **đúng một việc**. Nếu có thể extract đoạn code thành method con với tên rõ nghĩa,
method gốc đang làm quá nhiều.

- Tối đa **30 dòng logic** (không tính blank line, bracket, annotation) — **Checkstyle** `MethodLength`
- Cyclomatic complexity ≤ 10 per method, ≤ 50 per class — **PMD** `CyclomaticComplexity`

```java
// BAD — trộn validation + business logic + persistence hint
public ProductResult createProduct(CreateProductCommand cmd) {
    if (cmd.code() == null || cmd.code().isBlank()) throw ...;
    if (cmd.price().compareTo(BigDecimal.ZERO) < 0) throw ...;
    String normalized = cmd.name().toUpperCase().trim();
    boolean exists = productRepository.existsByCode(cmd.comId(), cmd.code());
    if (exists) throw ...;
    // ... 20 dòng tiếp
}

// GOOD — mỗi bước tách riêng, đọc như câu chuyện
public ProductResult createProduct(CreateProductCommand cmd) {
    validateCreateCommand(cmd);
    checkCodeUnique(cmd.comId(), cmd.code());
    String normalizedName = normalizeProductName(cmd.name());
    return productRepository.save(cmd.withNormalizedName(normalizedName));
}
```

### 2.2 One Level of Abstraction

Tất cả dòng trong một method phải ở cùng mức trừu tượng — không trộn business logic với JDBC detail.

### 2.3 Tham số — tối đa 3

```java
// BAD — 6 tham số
public void updatePrice(int id, String comId, BigDecimal newPrice, String updatedBy,
                        String reason, boolean requireApproval) { ... }

// GOOD — dùng Command record
public void updateBasePrice(UpdateBasePriceCommand cmd) { ... }
```

Quá 3 tham số → dùng `Command`/`Query` record (đã là chuẩn của project này).

### 2.4 Command–Query Separation (CQS)

Method phải **hoặc** thay đổi state **hoặc** trả kết quả, không làm cả hai:

```java
// BAD — vừa ghi vừa trả kết quả có side effect không rõ
public boolean setLifecycleState(int id, LifecycleState state) { ... }

// GOOD — tách rõ
public void changeLifecycle(ChangeLifecycleCommand cmd) { ... }  // command
public ProductResult getById(int id) { ... }                     // query
```

### 2.5 DRY — Knowledge, không phải Code

DRY áp dụng cho **logic giống nhau**, không phải code trùng tình cờ.
Hai đoạn code giống cú pháp nhưng phục vụ hai domain khác nhau thì **KHÔNG** gộp lại.

---

## 3. Comments — Class & Function

> **Enforce:** Checkstyle (`MissingJavadocType`, `MissingJavadocMethod` scope=public, `JavadocMethod`)
> Chất lượng nội dung (WHY vs WHAT) → **code review**

> Nguyên tắc nền: code tự diễn đạt là chính. Comment giải thích **WHY / ý định / ràng buộc**,
> không lặp lại WHAT. Comment viết bằng tiếng Việt hoặc Anh nhất quán theo team.

### 3.A Class — Javadoc BẮT BUỘC cho mọi class/interface public

- Một câu mô tả **trách nhiệm** của class (SRP — class làm gì, đại diện cho gì trong domain).
- Nêu vai trò trong kiến trúc nếu có ý nghĩa ("Inbound adapter REST", "Service nghiệp vụ catalog", "Outbound repository RDBMS").
- Ghi ràng buộc quan trọng: thread-safety, tenant-aware, transaction boundary.
- KHÔNG mô tả implementation detail; KHÔNG journal/lịch sử thay đổi.

```java
/**
 * Xử lý nghiệp vụ vòng đời sản phẩm: tạo, cập nhật, chuyển trạng thái, clone, merge.
 * Stateless & thread-safe — được gọi đồng thời từ REST/gRPC/MQ.
 * Là nơi duy nhất mở @Transactional cho luồng ghi catalog sản phẩm.
 */
@Service
public class ProductCatalogService { ... }

/**
 * Contract persistence cho Product: write + read-by-id qua RDBMS.
 * Implementation routing theo tenant × readOnly tại tầng persistence.
 * Service không bao giờ thấy entity — chỉ nhận Command, trả Result.
 */
public interface ProductRepository { ... }

/**
 * Inbound adapter REST cho Product — parse request, validate, map sang Command, gọi Service.
 * Không chứa business logic; không truy cập persistence trực tiếp.
 */
@RestController
public class ProductController { ... }
```

### 3.B Function/Method — theo mức độ hiển thị

**Public method — Javadoc BẮT BUỘC:**
- Một câu mô tả ý định (làm gì + vì sao).
- `@param` cho mỗi tham số (ý nghĩa, ràng buộc/giá trị hợp lệ).
- `@return` (ý nghĩa kết quả; nói rõ khi nào trả `Optional.empty()` / list rỗng).
- `@throws` cho mỗi exception có thể ném (đặc biệt `BusinessException` + điều kiện).
- Ghi side effect quan trọng: publish event, evict cache, gọi external, yêu cầu idempotency.

```java
/**
 * Chuyển trạng thái vòng đời sản phẩm theo state machine định nghĩa.
 * Ghi audit log khi chuyển thành công; publish ProductLifecycleChangedEvent sau commit.
 *
 * @param cmd thông tin chuyển trạng thái; productId phải tồn tại trong tenant
 * @throws ProductNotFoundException          nếu không tìm thấy sản phẩm
 * @throws InvalidLifecycleTransitionException nếu transition không hợp lệ (vd DISCONTINUED → ACTIVE)
 */
public void changeLifecycle(ChangeLifecycleCommand cmd) { ... }

/**
 * Tính giá hiệu dụng dựa trên số lượng mua và price tiers đang áp dụng.
 * Chọn tier best-fit (minQty lớn nhất mà ≤ quantity); không có tier nào phù hợp → trả basePrice.
 *
 * @param productId id sản phẩm
 * @param quantity  số lượng mua; phải ≥ 1
 * @return giá hiệu dụng sau áp dụng tier; bằng basePrice nếu không có tier nào phù hợp
 * @throws ProductNotFoundException nếu sản phẩm không tồn tại
 */
public BigDecimal calculateEffectivePrice(int productId, int quantity) { ... }
```

**Private/helper method:** KHÔNG bắt buộc Javadoc nếu tên đã đủ rõ.
Chỉ thêm comment khi logic phức tạp (thuật toán, điều kiện biên, workaround).

**Getter/setter/override hiển nhiên:** KHÔNG comment (noise). `@Override` không cần Javadoc trừ khi đổi hợp đồng.

### 3.C Comment trong thân hàm

Chỉ viết khi giải thích quyết định **không hiển nhiên**:

```java
// Dùng pessimistic lock vì tránh oversell khi REST/gRPC/MQ ghi đồng thời cùng product
// TODO: JIRA-234 — xem xét optimistic lock khi traffic thấp hơn

// > 20% thay đổi giá → tạo approval request, KHÔNG update ngay
// Ngưỡng 20% từ policy tài chính nội bộ (xem ADR-0xxx)
if (priceChangePct.compareTo(APPROVAL_THRESHOLD) > 0) { ... }
```

**Tuyệt đối cấm:**
- Comment lặp code: `// get product by id` trước `getProductById()`
- Commented-out code → dùng git history
- Journal comment: `// 2025-01-15: thêm field phone` → đã có git log
- Noise: `// default constructor`, `// getters`

### 3.D Mức enforce

| Loại | Công cụ |
|------|---------|
| Javadoc class/method public có mặt | Checkstyle `MissingJavadocType`, `MissingJavadocMethod` |
| `@param/@return/@throws` khớp chữ ký | Checkstyle `JavadocMethod validateThrows=true` |
| Chất lượng WHY vs WHAT | Code review |

---

## 4. Formatting

> **Enforce:** Spotless (google-java-format) + Checkstyle (`LineLength`, `AvoidStarImport`, `ImportOrder`)
> `mvn spotless:apply` fix tự động. `mvn spotless:check` + `mvn checkstyle:check` trong CI.

### 4.1 Quy tắc cơ bản

| Quy tắc | Giá trị | Enforce |
|---------|---------|---------|
| Dòng tối đa | 120 ký tự | Checkstyle `LineLength` |
| Indent | 4 spaces (không tab) | Spotless |
| Cấm trailing whitespace | — | Checkstyle `RegexpSingleline` |
| Cấm wildcard import | `import java.util.*` | Checkstyle `AvoidStarImport` |
| Thứ tự import | java → javax → third-party → project | Checkstyle `ImportOrder` |
| Magic number | extract constant/enum | Checkstyle `MagicNumber` |

### 4.2 Kích thước class

- Class ≤ 200–300 dòng — vượt quá → cân nhắc tách theo SRP (PMD `TooManyFields` max=15, `TooManyMethods` max=25)

### 4.3 Thứ tự thành phần trong class

```
1. Static constants
2. Instance fields
3. Constructor(s)
4. Public methods
5. Private/helper methods (đặt gần caller)
```

### 4.4 Import

```java
// Thứ tự đúng
import java.math.BigDecimal;           // 1. java.*
import java.util.List;

import jakarta.validation.Valid;        // 2. jakarta.*

import org.springframework.stereotype.Service;  // 3. third-party

import com.company.boilerplate.common.exception.BusinessException;  // 4. project
```

---

## 5. Error Handling

> **Enforce:** ArchUnit R14 (`Exception` phải extend `BaseException`), R16 (cấm throw generic),
> PMD (`AvoidCatchingGenericException`, `NullAssignment`), SpotBugs (`NP_*`)

### 5.1 Cây exception

Exception hierarchy nằm trong `domain/exception/` — **thuần Java, không import Spring, không mang `HttpStatus`**.
`HttpStatus` mapping tập trung tại `GlobalExceptionHandler` trong `presentation/web/`.

```
BaseException (RuntimeException)         ← domain/exception/
├── NotFoundException       (→ 404)      — entity không tồn tại
├── BadRequestException     (→ 400)      — input sai format/value
├── ConflictException       (→ 409)      — vi phạm uniqueness / state conflict
├── UnprocessableEntityException (→ 422) — input hợp lệ nhưng vi phạm business rule
└── SystemException         (→ 500)      — lỗi hạ tầng; không expose detail cho client
    └── cause               — original exception
```

Mỗi exception mang `errorCode` (stable string client nhận được) và message được resolve theo locale.
`HttpStatus` **KHÔNG** nằm trong domain exception — `GlobalExceptionHandler` map `type → status`.

**ErrorCode interface + enum:** mọi error code phải khai báo trong enum implements `ErrorCode`:

```java
// domain/exception/ErrorCode.java
public interface ErrorCode {
    String code();       // stable string gửi client: "PRODUCT_NOT_FOUND"
    String messageKey(); // i18n key: "error.product.not_found"
}

// Enum đặt trong package của subdomain (không phải domain/exception/ chung)
// domain/catalog/exception/ProductErrorCode.java
public enum ProductErrorCode implements ErrorCode {
    NOT_FOUND("PRODUCT_NOT_FOUND", "error.product.not_found"),
    CODE_DUPLICATE("PRODUCT_CODE_DUPLICATE", "error.product.code_duplicate");
    ...
}
```

Message template sống trong `src/main/resources/i18n/errors*.properties`.
`GlobalExceptionHandler` inject `MessageSource` và resolve theo `Accept-Language` header.

### 5.2 Quy tắc xử lý

**Throw sớm, catch muộn:** validate ở boundary (Controller/Consumer), xử lý tập trung ở `@RestControllerAdvice`.

```java
// GOOD — throw sớm với ErrorCode enum, không dùng string literal
public ProductResult getById(int id) {
    return productRepository.findById(id)
        .orElseThrow(() -> new NotFoundException(ProductErrorCode.NOT_FOUND, id));
}

// BAD — string literal rải rác, không type-safe
public ProductResult getById(int id) {
    return productRepository.findById(id)
        .orElseThrow(() -> new NotFoundException("PRODUCT_NOT_FOUND",
            "Sản phẩm id=" + id + " không tồn tại"));
}

// BAD — catch chung, nuốt exception
try {
    return productRepository.findById(id);
} catch (Exception e) {
    return null;
}
```

**Guard utility — thay thế inline null/blank/positive check:**

```java
// BAD — inline check rải rác trong service
if (comId <= 0) throw new BadRequestException("INVALID_COMPANY", "comId must be positive");
if (code == null || code.isBlank()) throw new BadRequestException("INVALID_CODE", "code blank");

// GOOD — Guard tập trung, type-safe, một dòng
Guard.positive(comId, CommonErrorCode.INVALID_COMPANY);
Guard.notBlank(code, ProductErrorCode.INVALID_CODE);
```

`Guard` nằm tại `common/util/Guard.java`; cung cấp: `notBlank`, `notEmpty`, `notNull`,
`positive(int)`, `positive(BigDecimal)`, `notNegativeIfPresent`, `future`, `futureOrPresent`.

**Các rule bắt buộc:**
- Cấm `catch (Exception e)` chung — bắt specific exception — **PMD** `AvoidCatchingGenericException`
- Cấm nuốt exception (catch mà không throw lại hoặc không log)
- Cấm return `null` — dùng `Optional<T>` cho query có thể không có kết quả
- Cấm dùng exception cho flow control (dùng `if/else`)
- Cấm throw `RuntimeException` raw — dùng subclass của `BaseException` (NotFoundException, BadRequestException, v.v.) — **ArchUnit R16**

### 5.3 Format error response chuẩn (RFC 7807)

```json
{
  "type": "https://docs.company.com/errors/product-not-found",
  "title": "Product Not Found",
  "status": 404,
  "detail": "Sản phẩm id=123 không tồn tại trong tenant mssql",
  "errorCode": "PRODUCT_NOT_FOUND",
  "traceId": "abc-123-def-456"
}
```

Tất cả lỗi REST trả về `application/problem+json` qua `GlobalExceptionHandler` (`@RestControllerAdvice`).

---

## 6. Logging

> **Enforce:** ArchUnit R11 (`Logger` phải `private static final`), R15 (cấm `System.out`),
> R16 (cấm `java.util.logging`). Chất lượng log → code review.

### 6.1 Framework

- Facade: **SLF4J** — `private static final Logger log = LoggerFactory.getLogger(Foo.class);`
- Implementation: **Logback** + **logstash-logback-encoder** (JSON structured, gửi Logstash)
- Annotation Lombok: `@Slf4j` nếu project dùng Lombok
- **Cấm** `System.out`, `System.err`, `printStackTrace()`, `java.util.logging`

### 6.2 Log Level

| Level | Khi nào | Ví dụ |
|-------|---------|-------|
| `ERROR` | System failure, cần alert/action ngay | DB down, circuit OPEN kéo dài |
| `WARN` | Bất thường nhưng recoverable | Circuit mở → fallback, retry thành công |
| `INFO` | Business flow quan trọng | Product created, price changed, lifecycle transitioned |
| `DEBUG` | Chi tiết troubleshoot khi cần | Query params, response body tóm tắt |
| `TRACE` | Fine-grained khi trace vấn đề cụ thể | Method entry/exit trong class đang debug |

### 6.3 Quy tắc bắt buộc

```java
// LUÔN dùng placeholder — cấm string concat
log.info("Product {} created in tenant {}", productId, tenantId);   // GOOD
log.info("Product " + productId + " created");                       // BAD — tạo String dù không log

// LUÔN log exception kèm full stack trace
log.error("Failed to import product batch, sessionId={}", sessionId, ex);  // GOOD
log.error("Failed: " + ex.getMessage());                                    // BAD — mất stack trace

// CẤM log sensitive data
log.info("User login: {}", username);             // GOOD
log.info("User: {} password: {}", user, pass);    // TUYỆT ĐỐI KHÔNG

// Logger phải private static final (ArchUnit R11)
private static final Logger log = LoggerFactory.getLogger(ProductCatalogService.class);
```

### 6.4 MDC — traceId / tenant

Mỗi request phải có `traceId` và `tenant` trong MDC để trace xuyên suốt:

```java
// Set trong TenantInterceptor / Filter
MDC.put("traceId", request.getHeader("X-Trace-Id"));
MDC.put("tenant", TenantContext.get());

// PHẢI clear trong afterCompletion / finally
MDC.clear();
```

Fields bắt buộc trong mọi log record: `traceId`, `spanId`, `service`, `tenant`, `level`, `timestamp`.

---

## 7. Class Design & SOLID

> **Enforce:** PMD (`TooManyFields`, `TooManyMethods`), ArchUnit R10 (constructor injection), R12 (final fields)
> SOLID → code review + ArchUnit ranh giới

### 7.1 Single Responsibility (SRP)

Mỗi class có **một và chỉ một lý do để thay đổi**:
- `ProductController` — chỉ lo REST I/O, không chứa logic
- `ProductCatalogService` — chỉ lo nghiệp vụ catalog
- `ProductRepository` — chỉ lo persistence interface

### 7.2 Open/Closed (OCP)

Thêm kênh input mới (gRPC → WebSocket) = thêm class trong `presentation/`, **không sửa** `application/`.
Thêm datasource mới = thêm impl trong `infrastructure/`, **không sửa** `application/`.

### 7.3 Dependency Inversion (DI) + Constructor Injection

**Cấm `@Autowired` trên field** — ArchUnit R10 enforce:

```java
// BAD — field injection
@Service
public class ProductCatalogService {
    @Autowired
    private ProductRepository productRepository;  // CẤM
}

// GOOD — constructor injection; fields final (R12)
@Service
public class ProductCatalogService {
    private final ProductRepository productRepository;
    private final ProductSearchRepository searchRepository;

    public ProductCatalogService(ProductRepository productRepository,
                                  ProductSearchRepository searchRepository) {
        this.productRepository = productRepository;
        this.searchRepository = searchRepository;
    }
}
```

### 7.4 Encapsulation

- Field luôn `private` (hoặc `protected` nếu cần inheritance)
- Field trong `@Service` phải `final` — stateless, thread-safe — **ArchUnit R12**
- Expose behavior qua method, không expose mutable internal state

### 7.5 Cohesion

Nếu một nhóm method chỉ dùng một nhóm field → tín hiệu tách class.
Ví dụ: `ProductCatalogService` phình to → tách `ProductImportService`, `ProductRelationshipService`.

### 7.6 Ngưỡng tách Service (xem ADR-0102)

> **Số lượng method là tín hiệu phụ. Tiêu chí chính là SRP: một lý do để thay đổi.**
> Khi service phức tạp → **tách service**, KHÔNG thêm interface (thêm interface không giải quyết complexity).

| Tín hiệu | Ngưỡng | Hành động | Enforce |
|----------|--------|-----------|---------|
| Public method / `@Service` | > 10 | Review SRP — hỏi: "service đang lo bao nhiêu việc?" | ArchUnit R17 (warn) |
| Tất cả method (public + private) / class | > 25 | **Build FAIL** | PMD `TooManyMethods` |
| Repository/dependency inject | > 2 | Tín hiệu mạnh — tách theo cụm trách nhiệm | Code review |
| Field / class | > 15 | **Build FAIL** | PMD `TooManyFields` |

**Cách tách đúng:**

```
// KHÔNG làm: thêm interface để "gọn" — god-interface không giải quyết gì
public interface ProductService { /* 20 method signatures */ }     // SAI
public class ProductServiceImpl implements ProductService { ... }  // SAI

// ĐÚNG: tách theo cụm trách nhiệm (SRP)
ProductCatalogService       — CRUD + lifecycle + clone + merge
ProductImportService        — bulk import, dry-run, session tracking
ProductRelationshipService  — quan hệ, bundle, pricing mode
```

**Ví dụ SPLIT SIGNAL comment trong code:**
```java
// SPLIT SIGNAL: nếu import cần media/promotions, tách ProductCloningService
// SPLIT SIGNAL: nếu merge chạm inventory/orders, tách ProductMergeService với saga logic
```

---

## 8. Objects vs Data Structures

> **Enforce:** ArchUnit R13 (Command/Query/Result/Request/Response/Event phải là `record`)

### 8.1 Phân biệt

| Loại | Package | Đặc điểm | Ví dụ |
|------|---------|----------|-------|
| Request DTO | `presentation/web/dto/` | Input REST. `record`. Không share giữa kênh | `ProductCreateRequest` |
| Response DTO | `presentation/web/dto/` | Output REST. `record` | `ProductResponse` |
| MQ Event DTO | `presentation/messaging/dto/` | Schema event. `record` | `ProductCreatedEvent` |
| Command | `application/{context}/command/` | Input application service — mọi kênh map về đây. `record` | `CreateProductCommand` |
| Result | `application/{context}/result/` | Output application service. `record` | `ProductDetailResult` |
| Domain Model | `domain/{context}/model/` | Enum, sealed interface thuộc domain. Thuần Java | `LifecycleState`, `RelationshipType` |
| Base Exception | `domain/exception/` | Extend `RuntimeException`. Không mang `HttpStatus` | `NotFoundException`, `ConflictException` |
| ErrorCode Enum | `domain/{context}/exception/` hoặc `common/exception/` | Implements `ErrorCode`; khai báo code + messageKey | `ProductErrorCode`, `CommonErrorCode` |
| JPA Entity | `infrastructure/relational/{context}/entity/` | Ánh xạ DB. `@Entity`. Không ra ngoài `infrastructure/` | `ProductJpaEntity` |
| ES Document | `infrastructure/nonrelational/{context}/document/` | Ánh xạ ES. Read-only | `ProductDocument` |

### 8.2 Record cho Command/Query/Result (Java 21)

```java
// Command — input của Service (immutable, không có setter)
public record CreateProductCommand(
    int comId,
    String code,
    String name,
    BigDecimal price,
    Integer groupId
) {}

// Result — output của Service (Service không trả entity)
public record ProductResult(
    int id,
    int comId,
    String code,
    String name,
    BigDecimal price,
    LifecycleState lifecycleState,
    Instant createdAt
) {}
```

**Quy tắc ranh giới:**
- Application service chỉ thấy `Command` (input), `Result` (output), repository interface trong `domain/`
- Controller/GrpcService/Consumer không import gì từ `infrastructure/`
- JPA Entity không bao giờ ra khỏi `infrastructure/relational/`

---

## 9. Java 21 Features

> **Enforce:** ArchUnit R13 (record bắt buộc cho các type nhất định)

### 9.1 Record — DTO, Command, Query, Event

Dùng `record` thay `class + Lombok @Value/@Data` cho mọi type thuần data:

```java
// GOOD — record (Java 21)
public record UpdateBasePriceCommand(int productId, BigDecimal newPrice, String updatedBy) {}

// OLD — class với Lombok (Java 11)
@Value
public class UpdateBasePriceCommand {
    int productId;
    BigDecimal newPrice;
    String updatedBy;
}
```

### 9.2 Sealed interface/class — domain model có tập giá trị xác định

```java
// Thay thế enum khi các case cần carry data khác nhau
public sealed interface ImportRowError permits FormatError, ValueError, DuplicateError {
    int rowIndex();
    String message();
}
public record FormatError(int rowIndex, String column, String message) implements ImportRowError {}
public record ValueError(int rowIndex, String column, Object value, String message) implements ImportRowError {}
```

### 9.3 Pattern Matching — thay explicit cast

```java
// GOOD — pattern matching
if (error instanceof FormatError fe) {
    log.warn("Format error at row {}, column {}", fe.rowIndex(), fe.column());
}

// Pattern matching switch
String describe = switch (state) {
    case DRAFT       -> "Chưa kích hoạt";
    case ACTIVE      -> "Đang kinh doanh";
    case DISCONTINUED -> "Ngừng kinh doanh";
};
```

### 9.4 Text Block — SQL, JSON template

```java
String sql = """
    SELECT p.id, p.code, p.name, p.price
      FROM product p
     WHERE p.com_id = :comId
       AND p.active = 1
     ORDER BY p.code
    """;
```

### 9.5 Virtual Threads — I/O-bound tasks

Bật qua config (Spring Boot 3.2+):
```yaml
spring.threads.virtual.enabled: true
```

Virtual threads phù hợp I/O-bound (gọi DB, ES, external API). CPU-bound vẫn dùng platform thread pool.

**SAFETY:** Virtual thread + `synchronized` = **pinning** (tắt mất lợi). Thay bằng `ReentrantLock`.

---

## 10. Architecture Rules R1–R18

> **Enforce:** ArchUnit test trong `src/test/java/.../arch/ArchitectureRulesTest.java`
> Vi phạm bất kỳ rule nào → **build fail** trong CI.

### Dependency Rule — presentation → application → domain ← infrastructure

| Rule | Mô tả | ArchUnit test |
|------|-------|--------------|
| **R1** | `presentation.*` CẤM truy cập `domain` hoặc `infrastructure` trực tiếp — phải đi qua `application` | `noClasses().that().resideInPackage("..presentation..")` `.should().accessClassesThat().resideInPackage("..infrastructure..")` |
| **R2** | `application.*` CẤM import implementation infrastructure | `noClasses().that().resideInPackage("..application..")` `.should().accessClassesThat().resideInPackage("..infrastructure..")` |
| **R3** | `infrastructure.*` CẤM phụ thuộc `presentation.*` | `noClasses().that().resideInPackage("..infrastructure..")` `.should().accessClassesThat().resideInPackage("..presentation..")` |

**Tại sao R1–R3 quan trọng?** Đây là ranh giới giúp swap kênh input và swap persistence độc lập nhau.
Nếu Controller gọi thẳng entity, thay DB sẽ phá vỡ Controller.

### Tách repository write/search (ISP)

| Rule | Mô tả |
|------|-------|
| **R4** | Interface repository phải kết thúc `Repository`; chỉ định nghĩa ở package `domain.*` |
| **R5** | Class implement `ProductRepository` chỉ được nằm trong `infrastructure.relational` |
| **R6** | Class implement `ProductSearchRepository` chỉ được nằm trong `infrastructure.search` |
| **R7** | `infrastructure.search` là **read-only** — CẤM method `save/delete/update/insert/create/modify/index` |

**Tại sao R7?** ES được CDC ngoài đồng bộ — service viết ES sẽ gây dual-write, vỡ consistency.

### Quy ước chung

| Rule | Mô tả |
|------|-------|
| **R8** | Controller kết thúc `Controller`, gRPC kết thúc `GrpcService`, consumer kết thúc `Consumer` |
| **R9** | `@Transactional` chỉ xuất hiện ở tầng `application` (không ở `presentation`/`infrastructure`) |

### Coding rules structural

| Rule | Mô tả | Enforce |
|------|-------|---------|
| **R10** | CẤM `@Autowired` trên field — bắt buộc constructor injection | ArchUnit |
| **R11** | Field `Logger` phải `private static final` | ArchUnit |
| **R12** | Field trong `@Service` phải `final` | ArchUnit |
| **R13** | Class trong `command`/`result`, hoặc tên kết thúc `Command`/`Query`/`Result`/`Request`/`Response`/`Event` phải là `record` | ArchUnit |
| **R14** | Class tên kết thúc `Exception` phải kế thừa `BaseException` | ArchUnit |
| **R15** | Cấm `System.out`, `System.err`, `printStackTrace()` | ArchUnit `NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS` |
| **R16** | Cấm `java.util.logging`; cấm throw `Exception`/`RuntimeException` chung | ArchUnit `NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING` + `NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS` |
| **R17** | `@Service` có > 10 public method → **build fail** (SRP guard — xem §7.6, ADR-0102) | ArchUnit custom condition |
| **R18** | Mọi public endpoint method (`@GetMapping`, `@PostMapping`, v.v.) phải có `@Operation` — bắt buộc swagger documentation | ArchUnit custom condition |

---

## 11. Performance & Concurrency

> **Enforce:** Code review (phần lớn); một số rule có thể thêm ArchUnit/PMD tùy team.
> Chi tiết đầy đủ: [`docs/rules/performance.md`](rules/performance.md)

### Checklist nhanh

**Thread Pool & Executor:**
- [ ] `@Async` luôn chỉ định executor name (`@Async("ioTaskExecutor")`)
- [ ] Không dùng default `SimpleAsyncTaskExecutor`
- [ ] Tách pool I/O-bound vs CPU-bound
- [ ] Queue capacity hữu hạn; có rejection policy (`CallerRunsPolicy`)
- [ ] Java 21: bật `spring.threads.virtual.enabled=true` cho I/O-bound

**Concurrency Safety:**
- [ ] Không có mutable field trong `@Service` singleton
- [ ] Không dùng `SimpleDateFormat` shared → dùng `DateTimeFormatter` (immutable)
- [ ] `ThreadLocal` (TenantContext) PHẢI `clear()` trong `afterCompletion` / `finally`
- [ ] `@Async` không gọi internal cùng class (proxy bypass)
- [ ] `@Transactional` không propagate sang `@Async` thread

**Parallel Stream:**
- [ ] Chỉ dùng cho CPU-bound, stateless, dataset lớn
- [ ] CẤM cho I/O call (DB/ES/API), trong servlet thread
- [ ] Dùng `Collector`, không mutate shared collection

**Caching:**
- [ ] Cache key **bắt buộc** chứa `tenantId` (multi-tenant)
- [ ] Mọi cache có TTL
- [ ] Evict cache SAU khi transaction commit (dùng `@TransactionalEventListener`)

**API:**
- [ ] List API bắt buộc có pagination
- [ ] HTTP client (gọi external) có connection pool + timeout

---

## 12. Database Performance

> **Enforce:** Code review + integration test đếm SQL.
> Chi tiết đầy đủ: [`docs/rules/database-performance.md`](rules/database-performance.md)

### Checklist nhanh

**Indexing:**
- [ ] FK columns (`product_id`, `product_group_id`) có index
- [ ] Cột lọc phổ biến (`com_id`, `code`, `active`, `normalized_name`) có composite index
- [ ] Index khai báo trong Liquibase; không over-index

**N+1 Query (cấm):**
- [ ] Association mặc định `LAZY`
- [ ] Lấy quan hệ bằng `JOIN FETCH` hoặc `@EntityGraph`
- [ ] Có test đếm SQL, fail nếu vượt ngưỡng
- [ ] List chỉ cần vài field → dùng projection/DTO query

**Bulk Insert:**
- [ ] CẤM dùng vòng lặp `repository.save()` cho bulk — dùng `JdbcTemplate.batchUpdate`
- [ ] PK là `int identity` — không đổi sang SEQUENCE

**Connection Pool (4 pools):**
- [ ] `LazyConnectionDataSourceProxy` bọc `AbstractRoutingDataSource` (tránh routing sai `readOnly`)
- [ ] Mỗi datasource có pool riêng: mssql-primary, mssql-secondary, pg-primary, pg-secondary
- [ ] `leakDetectionThreshold` cấu hình cho mọi pool

**Transaction:**
- [ ] KHÔNG gọi external API/MQ bên trong transaction DB đang mở
- [ ] Read-only query đánh dấu `@Transactional(readOnly = true)`
- [ ] Pagination bắt buộc; keyset pagination khi offset lớn

---

## 13. MapStruct in Infrastructure

> **Enforce:** Code review. Áp dụng cho `infrastructure.relational.*.adapter.*JpaMapper` và các
> mapper hạ tầng tương tự. Không áp dụng mặc định cho presentation mapper hay application mapper.
> Xem [ADR-0205](ADR/0205-mapstruct-mapping-rules.md).

### 13.1 Placement — mapper đặt cùng package adapter

```
infrastructure/relational/{context}/adapter/
    ProductJpaMapper.java              ← MapStruct interface
    ProductRelationalRepository.java   ← gọi mapper, không giữ transform inline
```

### 13.2 Phân loại `ignore = true` — bắt buộc thuộc một trong 4 nhóm

| Nhóm | Ý nghĩa | Ví dụ field |
|------|---------|------------|
| `generated` | DB sinh ra | `id` |
| `immutable` | Set một lần khi create, không ghi đè | `creator`, `createTime` |
| `managed elsewhere` | Hệ thống ngoài quản lý | `inventoryId`, `inventoryCount` |
| `out of scope` | Không thuộc use case này | field chỉ dùng ở flow khác |

```java
// ĐÚNG — intent rõ ràng
@Mapping(target = "id",             ignore = true)  // generated
@Mapping(target = "creator",        ignore = true)  // immutable
@Mapping(target = "createTime",     ignore = true)  // immutable
@Mapping(target = "inventoryId",    ignore = true)  // managed elsewhere
@Mapping(target = "inventoryCount", ignore = true)  // managed elsewhere
@Mapping(target = "updater",        source = "command.updater")
@Mapping(target = "updateTime",     source = "now")
void applyUpdate(@MappingTarget ProductJpaEntity entity, UpdateProductCommand command, LocalDateTime now);
```

### 13.3 `ignore = true` ≠ patch semantics

`ignore = true` nghĩa là field **không thuộc nguồn map**, giữ nguyên giá trị entity hiện có.
Không dùng để biểu diễn *"nếu command.field == null thì không update"*.

```java
// SAI — nhầm ignore = true với patch
@Mapping(target = "name", ignore = true)  // luôn bỏ qua name, kể cả khi có giá trị

// ĐÚNG — partial update có method riêng
@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
void applyPatch(@MappingTarget ProductJpaEntity entity, PatchProductCommand command);
```

### 13.4 Full update dùng `@MappingTarget`

```java
// ĐÚNG — mutate entity JPA đang track, không tạo mới
void applyUpdate(@MappingTarget ProductJpaEntity entity, UpdateProductCommand command, LocalDateTime now);
```

### 13.5 `expression` — chỉ cho data transform, không cho business rule

```java
// ĐÚNG — NFD normalization là kỹ thuật persistence, không phải business rule
@Mapping(target = "normalizedName", expression = "java(normalizeName(command.name()))")
ProductGroupJpaEntity toNewEntity(CreateGroupCommand command, LocalDateTime now);

default String normalizeName(String value) {
    return Normalizer.normalize(value, Normalizer.Form.NFD)
        .replaceAll("\\p{M}+", "")
        .trim()
        .toUpperCase(Locale.ROOT);
}

// SAI — business rule trong mapper
@Mapping(target = "tier", expression = "java(price.compareTo(THRESHOLD) > 0 ? PREMIUM : STANDARD)")
```

### 13.6 Timestamp — tham số, không gọi `now()` bên trong mapper

```java
// ĐÚNG — caller truyền now, test kiểm soát được
ProductJpaEntity toNewEntity(CreateProductCommand command, LocalDateTime now);

// SAI — không thể stub trong test
@Mapping(target = "createTime", expression = "java(java.time.LocalDateTime.now())")
```

### 13.7 Checklist review

- [ ] Mapper đặt trong `adapter/`, KHÔNG trong `entity/` hay `jpa/`
- [ ] Mỗi `ignore = true` thuộc một trong 4 nhóm: generated / immutable / managed elsewhere / out of scope
- [ ] Không dùng `ignore = true` để làm patch — partial update có method riêng
- [ ] Full update dùng `@MappingTarget`, không tạo entity mới rồi merge
- [ ] `expression` chỉ chứa data transform, không chứa business rule
- [ ] `LocalDateTime.now()` nằm ở caller, truyền vào mapper như tham số

---

## 14. Fault Tolerance & Circuit Breaker

> **Enforce:** Code review + integration test.
> **Áp dụng:** gọi external service qua HTTP/REST.
> **Không áp dụng:** inbound REST, DB call (HikariCP đủ), Kafka consumer (có DLQ riêng).

### 14.1 3 lớp kết hợp BẮT BUỘC — thứ tự quan trọng

```
TimeLimiter (ngoài) → CircuitBreaker → Retry (trong)
```

| Lớp | Vai trò | Thiếu thì sao |
|-----|---------|--------------|
| `TimeLimiter` | Fail fast sau N giây, không chờ TCP timeout | Thread bị giữ lâu, thread starvation |
| `CircuitBreaker` | Sau ngưỡng failure rate, mở circuit → fallback ngay | Retry liên tục bão hòa external service |
| `Retry` | Tự phục hồi transient error (connection refused, 503) | Transient error không tự hồi phục |

### 14.2 Vị trí đặt annotation — outbound adapter, KHÔNG Service

```java
// ĐÚNG — đặt trên class trong application/client/
@Component
public class ExternalPricingClient {

    private static final Logger log = LoggerFactory.getLogger(ExternalPricingClient.class);
    private final RestClient restClient;

    @CircuitBreaker(name = "externalPricing", fallbackMethod = "pricingFallback")
    @Retry(name = "externalPricing")
    @TimeLimiter(name = "externalPricing")
    public CompletableFuture<PricingResult> getPricing(PricingRequest request) {
        // @TimeLimiter yêu cầu CompletableFuture — KHÔNG được dùng return type thường
        return CompletableFuture.supplyAsync(() ->
            restClient.post().uri("/pricing").body(request).retrieve().body(PricingResult.class));
    }

    // Fallback read enrichment — partial result OK
    private CompletableFuture<PricingResult> pricingFallback(PricingRequest req, Throwable ex) {
        log.warn("Circuit open for externalPricing: {}", ex.getMessage());
        return CompletableFuture.completedFuture(PricingResult.defaultPricing());
    }
}

// SAI — annotation trên Service
@Service
public class ProductPricingService {
    @CircuitBreaker(...)  // KHÔNG — Service không biết circuit breaker tồn tại
    public void updateBasePrice(UpdateBasePriceCommand cmd) { ... }
}
```

### 14.3 Fallback — write vs read

```java
// Write operation — BẮT BUỘC throw BusinessException, không return default
private CompletableFuture<InventoryResult> inventoryFallback(InventoryRequest req, Throwable ex) {
    log.warn("Circuit open for externalInventory: {}", ex.getMessage());
    return CompletableFuture.failedFuture(
        new BusinessException("INVENTORY_SERVICE_UNAVAILABLE",
            "Dịch vụ kho tạm thời không khả dụng", HttpStatus.SERVICE_UNAVAILABLE));
}

// Read enrichment — partial/default result OK
private CompletableFuture<PricingResult> pricingFallback(PricingRequest req, Throwable ex) {
    log.warn("Circuit open for externalPricing, using default: {}", ex.getMessage());
    return CompletableFuture.completedFuture(PricingResult.defaultPricing());
}
```

### 14.4 Cấu hình — instance riêng per external service

```yaml
# KHÔNG dùng 1 config chung — mỗi external service có SLA khác nhau
resilience4j:
  circuitbreaker:
    instances:
      externalPricing:
        sliding-window-size: 10
        failure-rate-threshold: 50
        wait-duration-in-open-state: 30s
        ignore-exceptions:
          - com.company.boilerplate.common.exception.BusinessException
      externalInventory:
        sliding-window-size: 10
        failure-rate-threshold: 30       # inventory quan trọng hơn — ngưỡng thấp hơn
        wait-duration-in-open-state: 60s
        ignore-exceptions:
          - com.company.boilerplate.common.exception.BusinessException
  retry:
    instances:
      externalPricing:
        max-attempts: 3
        wait-duration: 500ms
        exponential-backoff-multiplier: 2
        # KHÔNG retry 4xx — lỗi client, retry vô ích
        ignore-exceptions:
          - org.springframework.web.client.HttpClientErrorException
      externalInventory:
        max-attempts: 2                  # write — ít retry hơn
  timelimiter:
    instances:
      externalPricing:
        timeout-duration: 3s
      externalInventory:
        timeout-duration: 5s
```

### 14.5 Observability

```yaml
management.health.circuitbreakers.enabled: true
```

- `/actuator/health` hiển thị `CLOSED` / `OPEN` / `HALF_OPEN` cho từng circuit
- Micrometer tự expose: `resilience4j_circuitbreaker_state`, `resilience4j_circuitbreaker_failure_rate`
- **Alert bắt buộc** khi `state = OPEN` kéo dài

### 14.6 Gotcha — 3 lỗi phổ biến

| Gotcha | Hậu quả | Fix |
|--------|---------|-----|
| Self-invocation: gọi `@CircuitBreaker` method từ cùng class | AOP proxy bị bypass → annotation không hoạt động | Outbound client phải ở class riêng, inject vào |
| Thiếu `spring-boot-starter-aop` trong classpath | Annotation bị bỏ qua **im lặng**, không báo lỗi | Verify bằng integration test circuit breaker |
| `@TimeLimiter` trên method sync (không return `CompletableFuture`) | `IllegalStateException` runtime | Wrap bằng `CompletableFuture.supplyAsync(...)` |

### 14.7 Checklist

- [ ] Annotation đặt trên **outbound adapter** (`application/client/`), KHÔNG trên application service
- [ ] Method return `CompletableFuture<T>`
- [ ] Mỗi external service có **instance config riêng**
- [ ] `ignore-exceptions` chứa `BusinessException`
- [ ] Fallback write → **throw `BusinessException(503)`**
- [ ] `spring-boot-starter-aop` trong `pom.xml`
- [ ] KHÔNG retry 4xx (`HttpClientErrorException`)
- [ ] Integration test: mock external lỗi 10 lần → verify `state = OPEN` + fallback được gọi

---

## 15. Boy Scout Rule & PR Checklist

> Luôn rời khỏi code sạch hơn lúc bạn đến.
> Mỗi lần đụng file: rename biến rõ hơn, extract method, xóa comment thừa, thêm `final`, thay `null` bằng `Optional`.

### Checklist trước khi tạo PR

**Naming & Structure:**
- [ ] Tên class/method/variable tiết lộ ý định, dùng ubiquitous language
- [ ] Method ≤ 30 dòng logic, làm đúng một việc
- [ ] Không tham số > 3 (hoặc đã dùng Command/Query)
- [ ] Không magic number/string → constant/enum
- [ ] Không commented-out code

**Error & Logging:**
- [ ] Exception dùng đúng `BusinessException`/`SystemException`
- [ ] Không `catch (Exception e)` chung
- [ ] Không return `null` cho query → dùng `Optional`
- [ ] Log dùng `{}` placeholder, không string concat
- [ ] Không log sensitive data (password, token, personal data)
- [ ] Logger là `private static final`

**Architecture:**
- [ ] `presentation.*` không import `infrastructure.*`
- [ ] `application.*` không import `infrastructure.*`
- [ ] `@Transactional` chỉ ở tầng `application`
- [ ] Không `@Autowired` field — constructor injection
- [ ] Field trong `@Service` là `final`
- [ ] Command/Query/Result/Request/Response/Event là `record`
- [ ] Exception kế thừa `BaseException`

**Performance & Safety:**
- [ ] Không mutable field trong `@Service`
- [ ] `TenantContext.clear()` được gọi trong `afterCompletion`
- [ ] List API có pagination
- [ ] Cache key chứa `tenantId`; có TTL
- [ ] Bulk insert dùng `JdbcTemplate.batchUpdate`, không loop `save()`
- [ ] Association mặc định `LAZY`; fetch join khi cần

**Test & Build:**
- [ ] `mvn test` PASS — unit test + ArchUnit R1–R17 PASS
- [ ] Coverage ≥ 80% (JaCoCo gate)
- [ ] `mvn spotless:check` + `mvn checkstyle:check` PASS
- [ ] Javadoc có mặt cho mọi class/method public
- [ ] Không có `TODO` mới nếu không kèm JIRA ticket

---

## Tài liệu liên quan

| Tài liệu | Nội dung |
|----------|---------|
| [`docs/rules/performance.md`](rules/performance.md) | Chi tiết Performance & Concurrency (9 mục) |
| [`docs/rules/database-performance.md`](rules/database-performance.md) | Chi tiết DB Performance (5 mục) |
| [`docs/rules/fault-tolerance.md`](rules/fault-tolerance.md) | Chi tiết Circuit Breaker & Fault Tolerance (8 mục) |
| [`docs/ARCHITECTURE.md`](ARCHITECTURE.md) | Clean Architecture có chọn lọc + ADR index |
| `docs/ADR/` | Architecture Decision Records (0001–0013) — source of truth |
| `CONTRIBUTING.md` | Definition of Done + PR template |

---

## Addendum: OpenAPI Documentation

> **Enforce:** ArchUnit R18 cho `@Operation`. `@Tag` hiện là rule bắt buộc theo convention và review.

- Mỗi `@RestController` phải có `@Tag(name = "...", description = "...")`.
- Mỗi public endpoint method có HTTP mapping phải có `@Operation(summary = "...")`.
- `@ApiResponse` được khuyến nghị cho lỗi đặc thù như `400`, `404`, `409`.
- `@Schema` không bắt buộc cho record DTO đơn giản vì springdoc tự suy ra được.
- Vi phạm bị chặn bởi ArchUnit R18.