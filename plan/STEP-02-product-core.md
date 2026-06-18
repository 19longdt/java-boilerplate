# STEP-02: Product Core — 5 Service Classes + Catalog Split Simulation

## Mục tiêu

Xây dựng lõi nghiệp vụ Product với **5 service tách biệt**, tổ chức theo domain sub-package.
`ProductCatalogService` được giả lập quá trình phình to → tách thành 3 service con.

| Service | Package | Trách nhiệm |
|---------|---------|-------------|
| `ProductCatalogService` | `application/catalog/` | Core CRUD + Lifecycle state machine + Clone/Merge |
| `ProductImportService` | `application/catalog/` | Bulk import pipeline + dry-run + session tracking |
| `ProductRelationshipService` | `application/catalog/` | RELATED/SUBSTITUTE/UPSELL/CROSSSELL + Bundle |
| `ProductPricingService` | `application/pricing/` | Base price + Tiers + Approval workflow + Scheduled |
| `ProductGroupService` | `application/group/` | Tree management + Batch move + Stats |

---

## ADR ràng buộc

| ADR | Quyết định liên quan |
|-----|---------------------|
| ADR-0001 | `@Transactional` chỉ ở application layer; service không biết DB/ES |
| ADR-0002 | Repository interface trả `Result`, không trả entity |
| ADR-0003 | Tách write repo vs search repo |
| ADR-0011 | R2, R4, R7, R9, R10, R12, R13, R14 |

---

## Prerequisite

- STEP-01 hoàn thành (`BaseException`, `NotFoundException`, `ConflictException`, `UnprocessableEntityException`, `SystemException` tồn tại trong `domain/exception/`)

---

## Files cần tạo

```
src/main/java/com/company/boilerplate/
│
├── domain/
│   ├── catalog/
│   │   ├── model/
│   │   │   ├── LifecycleState.java          ← enum: DRAFT, ACTIVE, DISCONTINUED
│   │   │   ├── RelationshipType.java        ← enum: RELATED, SUBSTITUTE, UPSELL, CROSSSELL
│   │   │   ├── BundlePricingMode.java       ← enum: FIXED, CALCULATED, COMPONENT
│   │   │   └── ImportSessionStatus.java     ← enum: IN_PROGRESS, COMPLETED, PARTIAL, FAILED
│   │   └── repository/
│   │       ├── ProductRepository.java
│   │       ├── ProductImportRepository.java
│   │       └── ProductRelationshipRepository.java
│   ├── pricing/
│   │   └── repository/
│   │       ├── ProductPriceHistoryRepository.java
│   │       └── ProductApprovalRepository.java
│   ├── group/
│   │   └── repository/
│   │       └── ProductGroupRepository.java
│   └── search/
│       └── repository/
│           └── ProductSearchRepository.java    ← read-only (R7)
│
├── application/
│   ├── catalog/
│   │   ├── ProductCatalogService.java
│   │   ├── ProductImportService.java
│   │   ├── ProductRelationshipService.java
│   │   ├── command/
│   │   │   ├── CreateProductCommand.java         ← record
│   │   │   ├── UpdateProductCommand.java         ← record
│   │   │   ├── ChangeLifecycleCommand.java       ← record
│   │   │   ├── CloneProductCommand.java          ← record
│   │   │   ├── MergeProductCommand.java          ← record
│   │   │   ├── BulkImportCommand.java            ← record
│   │   │   ├── DryRunImportCommand.java          ← record
│   │   │   ├── AddRelationshipCommand.java       ← record
│   │   │   ├── RemoveRelationshipCommand.java    ← record
│   │   │   └── CreateBundleCommand.java          ← record
│   │   └── result/
│   │       ├── ProductResult.java               ← record
│   │       ├── ProductSummaryResult.java        ← record
│   │       ├── ProductCloneResult.java          ← record
│   │       ├── DryRunImportResult.java          ← record
│   │       ├── BulkImportResult.java            ← record
│   │       ├── ImportSessionResult.java         ← record
│   │       ├── ProductRelationshipResult.java   ← record
│   │       └── ProductBundleResult.java         ← record
│   ├── pricing/
│   │   ├── ProductPricingService.java
│   │   ├── command/
│   │   │   ├── UpdateBasePriceCommand.java       ← record
│   │   │   ├── SetPriceTiersCommand.java         ← record
│   │   │   ├── SchedulePriceChangeCommand.java   ← record
│   │   │   └── ApprovePriceChangeCommand.java    ← record
│   │   └── result/
│   │       ├── PriceTierResult.java             ← record
│   │       ├── PriceHistoryResult.java          ← record
│   │       ├── PriceApprovalResult.java         ← record
│   │       └── ScheduledPriceResult.java        ← record
│   └── group/
│       ├── ProductGroupService.java
│       ├── command/
│       │   ├── CreateGroupCommand.java           ← record
│       │   ├── MoveGroupCommand.java             ← record
│       │   ├── AssignProductsCommand.java        ← record
│       │   └── MergeGroupsCommand.java           ← record
│       └── result/
│           ├── ProductGroupResult.java          ← record
│           ├── GroupTreeResult.java             ← record
│           └── GroupStatsResult.java            ← record
│
└── application/
    └── (query types — dùng chung cho search, tách thêm khi cần)
        ├── catalog/query/ProductQuery.java          ← record
        ├── catalog/query/ImportSessionQuery.java    ← record
        ├── catalog/query/RelationshipQuery.java     ← record
        ├── pricing/query/PriceHistoryQuery.java     ← record
        └── group/query/GroupTreeQuery.java          ← record

src/test/java/com/company/boilerplate/
└── application/
    ├── catalog/
    │   ├── ProductCatalogServiceTest.java
    │   ├── ProductImportServiceTest.java
    │   └── ProductRelationshipServiceTest.java
    ├── pricing/
    │   └── ProductPricingServiceTest.java
    └── group/
        └── ProductGroupServiceTest.java
```

---

## ArchUnit — domain sub-package

Rule R4 dùng `"..domain.."` (double-dot) → tự động match tất cả sub-package đệ quy.
R13 dùng `"..application..command.."` và `"..application..result.."` để match theo bounded context.

---

## PHASE A — ProductCatalogService "béo" (giả lập trước khi tách)

```java
@Service
public class ProductCatalogService {

    // DẤU HIỆU 1: 4 repository inject vào 1 class
    private final ProductRepository productRepository;
    private final ProductImportRepository importRepository;
    private final ProductRelationshipRepository relationshipRepository;
    private final ProductSearchRepository searchRepository;

    // ── NHÓM 1: CORE CRUD + LIFECYCLE ────────────────────────────────────
    @Transactional
    public ProductResult createProduct(CreateProductCommand cmd) { ... }

    @Transactional
    public void changeLifecycle(ChangeLifecycleCommand cmd) {
        // State machine: DRAFT → ACTIVE → DISCONTINUED
    }

    // ── NHÓM 2: BULK IMPORT ───────────────────────────────────────────────
    // DẤU HIỆU 2: ImportSession state riêng, không liên quan CRUD
    @Transactional(readOnly = true)
    public DryRunImportResult dryRunImport(DryRunImportCommand cmd) { ... }

    @Transactional
    public BulkImportResult bulkImport(BulkImportCommand cmd) { ... }

    // ── NHÓM 3: RELATIONSHIPS ─────────────────────────────────────────────
    // DẤU HIỆU 3: graph traversal + cyclic detection không liên quan lifecycle
    @Transactional
    public void addRelationship(AddRelationshipCommand cmd) { ... }

    @Transactional
    public ProductBundleResult createBundle(CreateBundleCommand cmd) { ... }
}
```

---

## PHASE B — Tách thành 3 service (kết quả cuối cùng cho catalog)

### application/catalog/ProductCatalogService.java

```java
@Service
public class ProductCatalogService {

    private final ProductRepository productRepository;        // ≤ 2 dependency
    private final ProductSearchRepository searchRepository;

    @Transactional
    public ProductResult createProduct(CreateProductCommand cmd) {
        // validate code unique trong comId → throw new ConflictException("PRODUCT_CODE_DUPLICATE", ...)
        // validate price >= 0, name not blank
        // normalizedName = stripDiacritics(uppercase(trim(name)))
        // lifecycleState = DRAFT
        // save + return
    }

    @Transactional
    public void changeLifecycle(ChangeLifecycleCommand cmd) {
        // Transition hợp lệ:
        //   DRAFT        → ACTIVE (pre-condition: price > 0, group != null)
        //   DRAFT        → DISCONTINUED
        //   ACTIVE       → DRAFT
        //   ACTIVE       → DISCONTINUED
        //   DISCONTINUED → (không có chuyển nào)
        // Vi phạm → throw new UnprocessableEntityException("INVALID_LIFECYCLE_TRANSITION", ...)
    }

    @Transactional
    public ProductCloneResult cloneProduct(CloneProductCommand cmd) {
        // SPLIT SIGNAL: nếu clone cần copy promotions, media, attachments
        // → tách ProductCloningService với configurable "what to clone"
    }

    @Transactional
    public ProductResult mergeProduct(MergeProductCommand cmd) {
        // SPLIT SIGNAL: merge cần xử lý inventory, order history
        // → tách ProductMergeService với saga/compensation pattern
    }
}
```

### application/catalog/ProductImportService.java

```java
@Service
public class ProductImportService {

    private final ProductImportRepository importRepository;
    private final ProductRepository productRepository;

    @Transactional(readOnly = true)
    public DryRunImportResult dryRunImport(DryRunImportCommand cmd) {
        // Không insert — validate + preview 5 bước
        // SPLIT SIGNAL: nhiều định dạng (CSV/Excel/JSON)
        // → tách ProductImportParserService (Strategy pattern)
    }

    @Transactional
    public BulkImportResult bulkImport(BulkImportCommand cmd) {
        // skipDuplicate = false: bất kỳ lỗi → throw new UnprocessableEntityException("IMPORT_VALIDATION_FAILED", ...)
        //                        chứa List<RowError>, 0 insert
    }
}
```

### application/catalog/ProductRelationshipService.java

```java
@Service
public class ProductRelationshipService {

    private final ProductRelationshipRepository relationshipRepository;
    private final ProductRepository productRepository;

    @Transactional
    public void addRelationship(AddRelationshipCommand cmd) {
        // SUBSTITUTE: cyclic A→B→C→A → throw new ConflictException("RELATIONSHIP_CYCLE", ...)
    }

    @Transactional
    public ProductBundleResult createBundle(CreateBundleCommand cmd) {
        // không bundle lồng bundle → throw new UnprocessableEntityException("BUNDLE_CYCLE", ...)
    }
}
```

### application/pricing/ProductPricingService.java

```java
@Service
public class ProductPricingService {

    private static final BigDecimal APPROVAL_THRESHOLD = new BigDecimal("0.20");

    private final ProductRepository productRepository;
    private final ProductPriceHistoryRepository historyRepository;
    private final ProductApprovalRepository approvalRepository;

    @Transactional
    public void updateBasePrice(UpdateBasePriceCommand cmd) {
        // % thay đổi > 20% → throw new UnprocessableEntityException("PRICE_APPROVAL_REQUIRED", ...)
        //                     (body chứa approvalId)
        // pending chưa xong → throw new ConflictException("PRICE_APPROVAL_PENDING", ...)
    }
}
```

### application/group/ProductGroupService.java

```java
@Service
public class ProductGroupService {

    private final ProductGroupRepository groupRepository;
    private final ProductRepository productRepository;

    @Transactional
    public void moveGroup(MoveGroupCommand cmd) {
        // target là con của source → throw new ConflictException("GROUP_CYCLIC_REFERENCE", ...)
        // SPLIT SIGNAL: cây sâu > 5 cấp
        // → đổi Materialized Path → Closure Table + tách ProductGroupTreeService
    }
}
```

---

## Coding Rules Checklist

| Rule | Kiểm tra |
|------|---------|
| R2 | 5 service classes không import `infrastructure/` |
| R4 | Repository interfaces nằm trong `domain.*`, tên kết thúc `Repository` |
| R7 | `ProductSearchRepository` không có write method |
| R9 | `@Transactional` chỉ ở `application` layer |
| R10 | Constructor injection |
| R12 | Tất cả field trong `@Service` là `final` |
| R13 | Tất cả Command/Query/Result là `record` |
| R14 | Exception extend `BaseException` (NotFoundException, ConflictException, ...) |

---

## Acceptance Criteria (Verify)

1. `mvn test` PASS — tất cả test PASS, ArchUnit R1–R17 PASS.
2. 5 service classes nằm đúng domain sub-package trong `application/`.
3. Repository interfaces nằm trong `domain/{context}/repository/`.
4. Domain model enums nằm trong `domain/catalog/model/`.
5. `ProductCatalogService` sau tách chỉ inject ≤ 2 repository.
6. Tất cả Command/Query/Result là `record`.
7. `dryRunImport` không gọi bất kỳ write method nào.
8. `bulkImport(skipDuplicate=false)` với 1 lỗi → 0 insert, exception chứa full error list.
9. `addRelationship(SUBSTITUTE)` cyclic A→B→C→A → `ConflictException`.
10. `changeLifecycle(DISCONTINUED→ACTIVE)` → `UnprocessableEntityException`.
11. `updateBasePrice` giá tăng > 20% → `UnprocessableEntityException`, không update DB.
12. `moveGroup` target là descendant của source → `ConflictException`.
13. Mọi method có ngưỡng tách đều có comment `// SPLIT SIGNAL:`.
14. Coverage ≥ 80% (JaCoCo trên package `application.*`).
