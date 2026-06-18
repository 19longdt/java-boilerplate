# STEP-03: DTO per Channel + MapStruct Mapping

## Mục tiêu

Tạo contract I/O riêng biệt cho từng kênh input (REST, gRPC, MQ) và wiring MapStruct mapper:
- REST DTOs (`presentation/web/dto/`) — request/response cho HTTP
- gRPC proto definition + generated stubs placeholder (`presentation/grpc/`)
- MQ Event DTOs (`presentation/messaging/dto/`) — schema Kafka event
- MapStruct mappers — map `Request/Event → Command` và `Result → Response`
- MapStruct mapper nội bộ (`infrastructure/relational/`) — map `entity ↔ Result` (placeholder, dùng STEP-04)

Sau bước này: mọi kênh có thể gọi application service qua đúng Command; `mvn compile` PASS.

---

## ADR ràng buộc

| ADR | Quyết định liên quan |
|-----|---------------------|
| ADR-0001 | Presentation layer mỏng — chỉ map I/O rồi gọi application service; không share DTO giữa kênh |
| ADR-0005 | Mỗi kênh có contract riêng; MQ consumer phải idempotent (idempotency implement STEP-05) |
| ADR-0011 | R1 (presentation không import infrastructure), R8 (naming convention), R13 (DTO là record) |

---

## Prerequisite

- STEP-02 hoàn thành (Command, Result, application service tồn tại)

---

## Files cần tạo

```
src/main/java/com/company/boilerplate/
├── presentation/
│   ├── web/
│   │   ├── dto/
│   │   │   ├── ProductCreateRequest.java       ← record
│   │   │   ├── ProductUpdatePriceRequest.java  ← record
│   │   │   ├── ProductAssignGroupRequest.java  ← record
│   │   │   ├── ProductResponse.java            ← record (mapped từ ProductResult)
│   │   │   └── ProductSearchResponse.java      ← record (mapped từ ProductResult)
│   │   └── mapper/
│   │       └── ProductWebMapper.java           ← MapStruct: Request→Command, Result→Response
│   ├── grpc/
│   │   ├── proto/
│   │   │   └── product.proto                   ← gRPC service + message definitions
│   │   └── mapper/
│   │       └── ProductGrpcMapper.java          ← MapStruct: proto→Command, Result→proto
│   └── messaging/
│       ├── dto/
│       │   ├── ProductCreatedEvent.java        ← record (consumed từ Kafka)
│       │   ├── ProductPriceUpdatedEvent.java   ← record
│       │   └── ProductGroupAssignedEvent.java  ← record
│       └── mapper/
│           └── ProductEventMapper.java         ← MapStruct: Event→Command
└── infrastructure/
    └── relational/
        └── mapper/
            └── ProductEntityMapper.java        ← placeholder, implement đầy đủ ở STEP-04
```

---

## Chi tiết thực hiện

### REST DTOs

Tất cả là `record` (R13). Dùng Jakarta Bean Validation annotation trực tiếp trên record component:

**`ProductCreateRequest`**: `comId` (NotNull), `code` (NotBlank, max=50), `name` (NotBlank, max=200), `price` (NotNull, ≥0), `groupId` (nullable), `unitIds` (nullable list)

**`ProductUpdatePriceRequest`**: `newPrice` (NotNull, ≥0), `updatedBy` (NotBlank)

**`ProductResponse`**: `id`, `comId`, `code`, `name`, `price`, `active`, `groupId`, `createdAt`, `updatedAt` — mirror của `ProductResult` nhưng tách riêng (có thể thêm/bỏ field REST mà không ảnh hưởng application service)

**`ProductSearchResponse`**: `id`, `code`, `name`, `price`, `groupIds` — subset phục vụ search list

### gRPC proto

File `product.proto` định nghĩa:
```protobuf
syntax = "proto3";
package com.company.boilerplate.presentation.grpc;

service ProductService {
  rpc CreateProduct(CreateProductRequest) returns (ProductResponse);
  rpc UpdateProductPrice(UpdateProductPriceRequest) returns (ProductResponse);
  rpc GetProductById(GetProductByIdRequest) returns (ProductResponse);
  rpc SearchProducts(SearchProductsRequest) returns (SearchProductsResponse);
}
```
- Đặt trong `src/main/proto/` (Maven Protobuf plugin scan)
- Generated classes không viết tay — dùng `protobuf-maven-plugin` hoặc pre-generated stub placeholder

### MQ Event DTOs

`ProductCreatedEvent`: `eventId` (UUID — idempotency key), `comId`, `productId`, `code`, `name`, `price`, `occurredAt`

Trường `eventId` là idempotency key — Consumer dùng để dedup (STEP-05).

### MapStruct mappers

Mapper đặt cùng layer với code dùng nó (presentation concern ở `presentation/`, infrastructure concern ở `infrastructure/`):

**`ProductWebMapper`** — `@Mapper(componentModel = "spring")` trong `presentation/web/mapper/`:
```java
CreateProductCommand toCommand(ProductCreateRequest request, @Context String comId);
ProductResponse toResponse(ProductResult result);
List<ProductResponse> toResponseList(List<ProductResult> results);
```

**`ProductGrpcMapper`** trong `presentation/grpc/mapper/`: proto request → Command, Result → proto response

**`ProductEventMapper`** trong `presentation/messaging/mapper/`: `ProductCreatedEvent → CreateProductCommand`

**Quy tắc mapper:**
- Compile-time generation — không reflection
- Unmapped field → compile warning (`unmappedTargetPolicy = ReportingPolicy.WARN`)
- `@Mapping(target = "comId", source = "comId")` khi tên field khác nhau
- MapStruct generated class (`*MapperImpl`) bị exclude khỏi PMD CPD và SpotBugs (đã config STEP-01)

### Mapper nội bộ infrastructure (placeholder)

`ProductEntityMapper.java` trong `infrastructure/relational/mapper/` — body để trống, implement đầy đủ ở STEP-04 khi có entity.

---

## Coding Rules Checklist

| Rule | Kiểm tra |
|------|---------|
| R1 | DTOs trong `presentation/` không import gì từ `infrastructure/` |
| R8 | Không có class vi phạm naming (DTOs là record, không cần suffix Controller/GrpcService/Consumer) |
| R13 | Tất cả Request/Response/Event là `record` |
| Checkstyle | `@Mapper` interface cần Javadoc |
| PMD | Không có unused import trong mapper |

---

## Acceptance Criteria (Verify)

1. `mvn compile` PASS — MapStruct generates `*MapperImpl` trong `target/generated-sources/`.
2. Tất cả DTO record tồn tại với đúng fields.
3. `ProductWebMapper`, `ProductGrpcMapper`, `ProductEventMapper` là `@Mapper(componentModel = "spring")`.
4. Không có DTO nào được share giữa các kênh (`presentation/web/dto/` ≠ `presentation/messaging/dto/`).
5. ArchUnit R1 PASS — không có class trong `presentation/` import từ `infrastructure/`.
6. ArchUnit R13 PASS — tất cả Request/Response/Event là record.
