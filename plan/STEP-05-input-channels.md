# STEP-05: Input Channels — REST + gRPC + MQ Consumer + Idempotency

## Mục tiêu

Implement 3 kênh input cùng gọi vào `ProductService` qua Command trung tính:
- `ProductController` — REST API với OpenAPI doc, error handling RFC 7807
- `ProductGrpcService` — gRPC service impl với interceptor exception mapping
- `ProductConsumer` — Kafka consumer, **idempotent**
- `IdempotencyStore` — abstraction tái dùng cho mọi consumer
- `GlobalExceptionHandler` — `@RestControllerAdvice`, map exception → Problem Details

Thêm/bỏ một kênh = thêm/bỏ class trong `api/`, không đụng `service/` (ADR-0001).

---

## ADR ràng buộc

| ADR | Quyết định liên quan |
|-----|---------------------|
| ADR-0001 | Input layer mỏng — parse/validate/map rồi gọi Service; không duplicate logic |
| ADR-0005 | Dynamic input; MQ at-least-once → consumer PHẢI idempotent; DLQ + retry |
| ADR-0011 | R1 (api không access persistence), R8 (naming: Controller/GrpcService/Consumer) |

---

## Prerequisite

- STEP-02 (ProductService, Command, Result)
- STEP-03 (DTOs, Mappers)
- STEP-04 (Persistence wired — để idempotency table có thể tạo)

---

## Files cần tạo

```
src/main/java/com/company/boilerplate/
├── api/
│   ├── web/
│   │   └── ProductController.java                  ← @RestController, /api/v1/products
│   ├── grpc/
│   │   └── ProductGrpcService.java                 ← implements proto stub
│   └── messaging/
│       └── ProductConsumer.java                    ← @KafkaListener, idempotent
└── common/
    ├── exception/
    │   └── GlobalExceptionHandler.java             ← @RestControllerAdvice, RFC 7807
    └── idempotency/
        ├── IdempotencyStore.java                   ← interface
        ├── JdbcIdempotencyStore.java               ← implementation (bảng processed_message)
        ├── IdempotencyRecord.java                  ← record (messageId, status, processedAt)
        └── ProcessedMessageJpaEntity.java          ← @Entity cho bảng processed_message

src/main/resources/db/changelog/common/
└── 003-create-idempotency-table.xml                ← bảng processed_message

src/test/java/com/company/boilerplate/
└── api/web/
    └── ProductControllerTest.java                  ← @WebMvcTest, unit test controller
```

---

## Chi tiết thực hiện

### ProductController

```java
@RestController
@RequestMapping("/api/v1/products")
public class ProductController {
    private final ProductService productService;
    private final ProductWebMapper mapper;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse createProduct(@Valid @RequestBody ProductCreateRequest request) {
        return mapper.toResponse(productService.createProduct(mapper.toCommand(request)));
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

- Không có `@Transactional` (R9)
- Không import `persistence/` (R1)
- OpenAPI annotations: `@Tag`, `@Operation`, `@ApiResponse`
- Validate input qua `@Valid` + Jakarta Bean Validation

### GlobalExceptionHandler

```java
@RestControllerAdvice
public class GlobalExceptionHandler {

    // Map BusinessException → RFC 7807 ProblemDetail
    @ExceptionHandler(BusinessException.class)
    public ProblemDetail handleBusiness(BusinessException ex, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(ex.getHttpStatus(), ex.getMessage());
        problem.setProperty("errorCode", ex.getErrorCode());
        problem.setProperty("traceId", MDC.get("traceId"));
        return problem;
    }

    // Map SystemException → 500
    @ExceptionHandler(SystemException.class)
    public ProblemDetail handleSystem(SystemException ex) { ... }

    // Validation errors → 400
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) { ... }
}
```

Dùng Spring 6 `ProblemDetail` native — không cần library ngoài.

### ProductGrpcService

```java
@GrpcService
public class ProductGrpcService extends ProductServiceGrpc.ProductServiceImplBase {
    private final ProductService productService;
    private final ProductGrpcMapper mapper;

    @Override
    public void createProduct(CreateProductRequest request, StreamObserver<ProductResponse> observer) {
        try {
            ProductResult result = productService.createProduct(mapper.toCommand(request));
            observer.onNext(mapper.toProto(result));
            observer.onCompleted();
        } catch (BusinessException ex) {
            observer.onError(Status.fromCode(mapToGrpcStatus(ex)).withDescription(ex.getMessage()).asRuntimeException());
        }
    }
}
```

### ProductConsumer (Kafka — Idempotent)

```java
@Component
public class ProductConsumer {
    private final ProductService productService;
    private final IdempotencyStore idempotencyStore;
    private final ProductEventMapper mapper;

    @KafkaListener(topics = "${app.kafka.topics.product-events}", groupId = "${spring.kafka.consumer.group-id}")
    @Transactional  // ← KHÔNG ĐƯỢC — R9: @Transactional chỉ ở service layer
    public void consume(ProductCreatedEvent event) {
        // Idempotency check trong service layer, không ở consumer
        if (idempotencyStore.isProcessed(event.eventId())) return;
        productService.createProduct(mapper.toCommand(event));
        idempotencyStore.markProcessed(event.eventId());
    }
}
```

**Lưu ý R9:** Consumer KHÔNG được có `@Transactional`. Transaction được quản lý bởi `ProductService`. `idempotencyStore.isProcessed` + `markProcessed` phải atomic — xem `JdbcIdempotencyStore`.

### IdempotencyStore

```java
public interface IdempotencyStore {
    boolean isProcessed(String messageId);
    void markProcessed(String messageId);
}
```

`JdbcIdempotencyStore` dùng `INSERT ... WHERE NOT EXISTS` (upsert) để atomic check-and-mark trong cùng transaction của Service. Bảng `processed_message`: `(message_id PK, processed_at, status)`.

### DLQ + Retry

Cấu hình `DefaultErrorHandler` với `DeadLetterPublishingRecoverer` trong Kafka config:
- Retry 3 lần với backoff
- Sau 3 lần → publish sang DLQ topic `{topic}.DLT`
- Không block consumer thread

---

## Coding Rules Checklist

| Rule | Kiểm tra |
|------|---------|
| R1 | `ProductController`, `ProductGrpcService`, `ProductConsumer` không import `persistence/` |
| R8 | Tên class đúng suffix: `Controller`, `GrpcService`, `Consumer` |
| R9 | `@Transactional` KHÔNG có trên `ProductConsumer` — transaction nằm trong Service |
| R10 | Constructor injection cho tất cả — không `@Autowired` field |
| R13 | `ProductCreateRequest`, event DTOs là record |
| R14 | Không throw `RuntimeException` raw trong controller/consumer |
| R15 | Không `System.out.println` trong bất kỳ class nào |

---

## Acceptance Criteria (Verify)

1. `mvn test` PASS — `ProductControllerTest` với `@WebMvcTest`: POST `/api/v1/products` → 201; GET không tồn tại → 404 ProblemDetail.
2. `ProductController`, `ProductGrpcService`, `ProductConsumer` — ArchUnit R1 PASS (không access persistence).
3. ArchUnit R8 PASS — tên class đúng suffix.
4. `ProductConsumer` không có `@Transactional` annotation.
5. Kafka DLQ cấu hình: message lỗi sau 3 retry → topic `product-events.DLT`.
6. `IdempotencyStore` tồn tại với 2 implementation hook (interface + JdbcIdempotencyStore).
7. Bật/tắt kênh qua property: `app.inbound.grpc.enabled=false` → gRPC server không start.
