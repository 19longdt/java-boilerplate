# STEP-05: Input Channels — REST + gRPC + MQ Consumer + Idempotency

## Mục tiêu

Implement 3 kênh input cùng gọi vào application service qua Command trung tính:
- `ProductController` — REST API với OpenAPI doc, error handling RFC 7807
- `ProductGrpcService` — gRPC service impl với interceptor exception mapping
- `ProductConsumer` — Kafka consumer, **idempotent**
- `IdempotencyStore` — abstraction tái dùng cho mọi consumer
- `GlobalExceptionHandler` — `@RestControllerAdvice` trong `presentation/web/`, map domain exception → Problem Details

Thêm/bỏ một kênh = thêm/bỏ class trong `presentation/`, không đụng `application/` (ADR-0001).

---

## ADR ràng buộc

| ADR | Quyết định liên quan |
|-----|---------------------|
| ADR-0001 | Presentation layer mỏng — parse/validate/map rồi gọi application service; không duplicate logic |
| ADR-0005 | Dynamic input; MQ at-least-once → consumer PHẢI idempotent; DLQ + retry |
| ADR-0011 | R1 (presentation không access infrastructure), R8 (naming: Controller/GrpcService/Consumer), R9 (@Transactional chỉ ở application) |

---

## Prerequisite

- STEP-02 (application services, Command, Result)
- STEP-03 (DTOs, Mappers)
- STEP-04 (Persistence wired — để idempotency table có thể tạo)

---

## Files cần tạo

```
src/main/java/com/company/boilerplate/
├── presentation/
│   ├── web/
│   │   ├── ProductController.java                  ← @RestController, /api/v1/products
│   │   └── GlobalExceptionHandler.java             ← @RestControllerAdvice, RFC 7807
│   │                                                  (map domain/exception/* → HTTP status)
│   ├── grpc/
│   │   └── ProductGrpcService.java                 ← implements proto stub
│   └── messaging/
│       └── ProductConsumer.java                    ← @KafkaListener, idempotent
└── application/
    └── idempotency/
        ├── IdempotencyStore.java                   ← interface
        └── JdbcIdempotencyStore.java               ← implementation (bảng processed_message)

src/main/resources/db/changelog/common/
└── 003-create-idempotency-table.xml                ← bảng processed_message

src/test/java/com/company/boilerplate/
└── presentation/web/
    └── ProductControllerTest.java                  ← @WebMvcTest, unit test controller
```

---

## Chi tiết thực hiện

### ProductController

```java
@RestController
@RequestMapping("/api/v1/products")
public class ProductController {
    private final ProductCatalogService productCatalogService;
    private final ProductWebMapper mapper;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse createProduct(@Valid @RequestBody ProductCreateRequest request) {
        return mapper.toResponse(
            productCatalogService.createProduct(mapper.toCommand(request)));
    }

    @PutMapping("/{id}/price")
    public ProductResponse updatePrice(@PathVariable int id,
                                       @Valid @RequestBody ProductUpdatePriceRequest request) { ... }

    @GetMapping("/{id}")
    public ProductResponse getById(@PathVariable int id) { ... }

    @GetMapping("/search")
    public Page<ProductSearchResponse> search(@Valid ProductQuery query, Pageable pageable) { ... }
}
```

- Không có `@Transactional` — transaction nằm trong `application/`
- Không import `infrastructure/` (R1)
- OpenAPI annotations: `@Tag`, `@Operation`, `@ApiResponse`
- Validate input qua `@Valid` + Jakarta Bean Validation

### GlobalExceptionHandler

```java
@RestControllerAdvice
public class GlobalExceptionHandler {

    // Map domain exception type → HTTP status (HttpStatus không nằm trong domain)
    @ExceptionHandler(NotFoundException.class)
    public ProblemDetail handleNotFound(NotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setProperty("errorCode", ex.getErrorCode());
        problem.setProperty("traceId", MDC.get("traceId"));
        return problem;
    }

    @ExceptionHandler(ConflictException.class)
    public ProblemDetail handleConflict(ConflictException ex) { ... }  // 409

    @ExceptionHandler(UnprocessableEntityException.class)
    public ProblemDetail handleUnprocessable(UnprocessableEntityException ex) { ... }  // 422

    @ExceptionHandler(BadRequestException.class)
    public ProblemDetail handleBadRequest(BadRequestException ex) { ... }  // 400

    @ExceptionHandler(SystemException.class)
    public ProblemDetail handleSystem(SystemException ex) { ... }  // 500

    // Validation errors → 400
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) { ... }
}
```

Dùng Spring 6 `ProblemDetail` native. `GlobalExceptionHandler` là nơi DUY NHẤT biết `HttpStatus` mapping — domain layer thuần Java không có `HttpStatus`.

### ProductGrpcService

```java
@GrpcService
public class ProductGrpcService extends ProductServiceGrpc.ProductServiceImplBase {
    private final ProductCatalogService productCatalogService;
    private final ProductGrpcMapper mapper;

    @Override
    public void createProduct(CreateProductRequest request, StreamObserver<ProductResponse> observer) {
        try {
            ProductResult result = productCatalogService.createProduct(mapper.toCommand(request));
            observer.onNext(mapper.toProto(result));
            observer.onCompleted();
        } catch (NotFoundException ex) {
            observer.onError(Status.NOT_FOUND.withDescription(ex.getMessage()).asRuntimeException());
        } catch (ConflictException ex) {
            observer.onError(Status.ALREADY_EXISTS.withDescription(ex.getMessage()).asRuntimeException());
        }
    }
}
```

### ProductConsumer (Kafka — Idempotent)

```java
@Component
public class ProductConsumer {
    private final ProductCatalogService productCatalogService;
    private final IdempotencyStore idempotencyStore;
    private final ProductEventMapper mapper;

    @KafkaListener(topics = "${app.kafka.topics.product-events}",
                   groupId = "${spring.kafka.consumer.group-id}")
    // KHÔNG có @Transactional — R9: transaction nằm trong application service
    public void consume(ProductCreatedEvent event) {
        if (idempotencyStore.isProcessed(event.eventId())) return;
        productCatalogService.createProduct(mapper.toCommand(event));
        idempotencyStore.markProcessed(event.eventId());
    }
}
```

### IdempotencyStore

```java
public interface IdempotencyStore {
    boolean isProcessed(String messageId);
    void markProcessed(String messageId);
}
```

`JdbcIdempotencyStore` trong `application/idempotency/` dùng `INSERT ... WHERE NOT EXISTS` (atomic check-and-mark). Bảng `processed_message`: `(message_id PK, processed_at, status)`.

### DLQ + Retry

Cấu hình `DefaultErrorHandler` với `DeadLetterPublishingRecoverer` trong Kafka config:
- Retry 3 lần với backoff
- Sau 3 lần → publish sang DLQ topic `{topic}.DLT`

---

## Coding Rules Checklist

| Rule | Kiểm tra |
|------|---------|
| R1 | `ProductController`, `ProductGrpcService`, `ProductConsumer` không import `infrastructure/` |
| R8 | Tên class đúng suffix: `Controller`, `GrpcService`, `Consumer` |
| R9 | `@Transactional` KHÔNG có trên `ProductConsumer` — transaction nằm trong application service |
| R10 | Constructor injection cho tất cả |
| R13 | Request/event DTOs là record |
| R14 | Không throw raw exception — dùng `NotFoundException`, `ConflictException`, v.v. |

---

## Acceptance Criteria (Verify)

1. `mvn test` PASS — `ProductControllerTest`: POST → 201; GET không tồn tại → 404 ProblemDetail với `errorCode`.
2. ArchUnit R1 PASS — `presentation/` không import `infrastructure/`.
3. ArchUnit R8 PASS — tên class đúng suffix.
4. ArchUnit R9 PASS — `ProductConsumer` không có `@Transactional`.
5. Kafka DLQ cấu hình: message lỗi sau 3 retry → topic `product-events.DLT`.
6. `IdempotencyStore` interface + `JdbcIdempotencyStore` tồn tại.
7. Bật/tắt kênh qua property: `app.inbound.grpc.enabled=false` → gRPC server không start.
