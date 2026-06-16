# STEP-02: Product Core — 5 Service Classes + Catalog Split Simulation

## Mục tiêu

Xây dựng lõi nghiệp vụ Product với **5 service tách biệt**, tổ chức theo domain sub-package.
`ProductCatalogService` được giả lập quá trình phình to → tách thành 3 service con.

| Service | Domain sub-package | Trách nhiệm |
|---------|-------------------|-------------|
| `ProductCatalogService` | `service/catalog/` | Core CRUD + Lifecycle state machine + Clone/Merge |
| `ProductImportService` | `service/catalog/` | Bulk import pipeline + dry-run + session tracking |
| `ProductRelationshipService` | `service/catalog/` | RELATED/SUBSTITUTE/UPSELL/CROSSSELL + Bundle |
| `ProductPricingService` | `service/pricing/` | Base price + Tiers + Approval workflow + Scheduled |
| `ProductGroupService` | `service/group/` | Tree management + Batch move + Stats |

---

## ADR ràng buộc

| ADR | Quyết định liên quan |
|-----|---------------------|
| ADR-0001 | `@Transactional` chỉ ở service layer; service không biết DB/ES |
| ADR-0002 | Repository interface trả `Result`, không trả entity |
| ADR-0003 | Tách write repo vs search repo |
| ADR-0011 | R2, R4, R7, R9, R10, R12, R13, R14 |

---

## Prerequisite

- STEP-01 hoàn thành (`BaseException`, `BusinessException`, `SystemException` tồn tại)

---

## Files cần tạo

```
src/main/java/com/company/boilerplate/
│
├── repository/
│   ├── catalog/
│   │   ├── ProductRepository.java
│   │   ├── ProductImportRepository.java
│   │   └── ProductRelationshipRepository.java
│   ├── pricing/
│   │   ├── ProductPriceHistoryRepository.java
│   │   └── ProductApprovalRepository.java
│   ├── group/
│   │   └── ProductGroupRepository.java
│   └── search/
│       └── ProductSearchRepository.java          ← read-only (R7)
│
├── service/
│   ├── catalog/
│   │   ├── ProductCatalogService.java
│   │   ├── ProductImportService.java
│   │   └── ProductRelationshipService.java
│   ├── pricing/
│   │   └── ProductPricingService.java
│   ├── group/
│   │   └── ProductGroupService.java
│   │
│   ├── command/
│   │   ├── catalog/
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
│   │   ├── pricing/
│   │   │   ├── UpdateBasePriceCommand.java       ← record
│   │   │   ├── SetPriceTiersCommand.java         ← record
│   │   │   ├── SchedulePriceChangeCommand.java   ← record
│   │   │   └── ApprovePriceChangeCommand.java    ← record
│   │   └── group/
│   │       ├── CreateGroupCommand.java           ← record
│   │       ├── MoveGroupCommand.java             ← record
│   │       ├── AssignProductsCommand.java        ← record
│   │       └── MergeGroupsCommand.java           ← record
│   │
│   ├── query/
│   │   ├── ProductQuery.java                    ← record
│   │   ├── PriceHistoryQuery.java               ← record
│   │   ├── GroupTreeQuery.java                  ← record
│   │   ├── ImportSessionQuery.java              ← record
│   │   └── RelationshipQuery.java               ← record
│   │
│   └── result/
│       ├── catalog/
│       │   ├── ProductResult.java               ← record
│       │   ├── ProductSummaryResult.java        ← record
│       │   ├── ProductCloneResult.java          ← record
│       │   ├── DryRunImportResult.java          ← record
│       │   ├── BulkImportResult.java            ← record
│       │   ├── ImportSessionResult.java         ← record
│       │   ├── ProductRelationshipResult.java   ← record
│       │   └── ProductBundleResult.java         ← record
│       ├── pricing/
│       │   ├── PriceTierResult.java             ← record
│       │   ├── PriceHistoryResult.java          ← record
│       │   ├── PriceApprovalResult.java         ← record
│       │   └── ScheduledPriceResult.java        ← record
│       └── group/
│           ├── ProductGroupResult.java          ← record
│           ├── GroupTreeResult.java             ← record
│           └── GroupStatsResult.java            ← record
│
└── common/exception/
    ├── ProductNotFoundException.java
    ├── ProductCodeDuplicateException.java
    ├── InvalidLifecycleTransitionException.java
    ├── PriceApprovalRequiredException.java
    ├── GroupCyclicReferenceException.java
    ├── ImportValidationException.java            ← chứa List<RowError>
    └── RelationshipCycleException.java

src/test/java/com/company/boilerplate/service/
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

Rule R4 dùng `"..repository.."` (double-dot) → tự động match tất cả sub-package đệ quy.
Không cần thay đổi rule, chỉ verify lại sau khi di chuyển files.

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
    public ProductResult updateProduct(UpdateProductCommand cmd) { ... }

    @Transactional
    public void changeLifecycle(ChangeLifecycleCommand cmd) {
        // State machine: DRAFT → ACTIVE → DISCONTINUED
    }

    @Transactional
    public ProductCloneResult cloneProduct(CloneProductCommand cmd) { ... }

    @Transactional
    public ProductResult mergeProduct(MergeProductCommand cmd) { ... }

    // ── NHÓM 2: BULK IMPORT ───────────────────────────────────────────────
    // DẤU HIỆU 2: ImportSession state riêng, không liên quan CRUD
    @Transactional(readOnly = true)
    public DryRunImportResult dryRunImport(DryRunImportCommand cmd) { ... }

    @Transactional
    public BulkImportResult bulkImport(BulkImportCommand cmd) { ... }

    @Transactional(readOnly = true)
    public ImportSessionResult getImportSession(String sessionId) { ... }

    // ── NHÓM 3: RELATIONSHIPS ─────────────────────────────────────────────
    // DẤU HIỆU 3: graph traversal + cyclic detection không liên quan lifecycle
    @Transactional
    public void addRelationship(AddRelationshipCommand cmd) { ... }

    @Transactional
    public ProductBundleResult createBundle(CreateBundleCommand cmd) { ... }

    @Transactional(readOnly = true)
    public List<ProductRelationshipResult> getRelationships(RelationshipQuery query) { ... }
}
```

---

## PHASE B — Tách thành 3 service (kết quả cuối cùng cho catalog)

---

### service/catalog/ProductCatalogService.java

```java
@Service
public class ProductCatalogService {

    private final ProductRepository productRepository;        // ≤ 2 dependency
    private final ProductSearchRepository searchRepository;

    @Transactional
    public ProductResult createProduct(CreateProductCommand cmd) {
        // validate code unique trong comId → ProductCodeDuplicateException 409
        // validate price >= 0, name not blank
        // normalizedName = stripDiacritics(uppercase(trim(name)))
        // lifecycleState = DRAFT
        // save + return
    }

    @Transactional
    public ProductResult updateProduct(UpdateProductCommand cmd) {
        // load → 404
        // DISCONTINUED → InvalidLifecycleTransitionException 422
        // delta detect: chỉ update field thực sự thay đổi
        // code thay đổi → re-check unique; name thay đổi → re-normalize
    }

    @Transactional
    public void changeLifecycle(ChangeLifecycleCommand cmd) {
        // Transition hợp lệ:
        //   DRAFT        → ACTIVE (pre-condition: price > 0, group != null)
        //   DRAFT        → DISCONTINUED
        //   ACTIVE       → DRAFT
        //   ACTIVE       → DISCONTINUED
        //   DISCONTINUED → (không có chuyển nào)
        // Vi phạm → InvalidLifecycleTransitionException 422
    }

    @Transactional
    public ProductCloneResult cloneProduct(CloneProductCommand cmd) {
        // load source (incl. priceTiers + groupId)
        // validate newCode unique
        // clone: copy fields, lifecycleState = DRAFT, deep copy price tiers
        //
        // SPLIT SIGNAL: nếu clone cần copy promotions, media, attachments
        // → tách ProductCloningService với configurable "what to clone"
    }

    @Transactional
    public ProductResult mergeProduct(MergeProductCommand cmd) {
        // source + target cùng comId, cả hai ACTIVE, source ≠ target
        // transfer relationships của source → repoint sang target
        // ghi audit: "Merged from product {sourceId}"
        // source → DISCONTINUED, reason = "merged into {targetId}"
        //
        // SPLIT SIGNAL: merge cần xử lý inventory, order history
        // → tách ProductMergeService với saga/compensation pattern
    }

    @Transactional(readOnly = true)
    public ProductResult getById(int id) { /* load or 404 */ }

    @Transactional(readOnly = true)
    public Page<ProductSearchResult> search(ProductQuery query, Pageable pageable) { }
}
```

---

### service/catalog/ProductImportService.java

```java
@Service
public class ProductImportService {

    private final ProductImportRepository importRepository;
    private final ProductRepository productRepository;

    @Transactional(readOnly = true)
    public DryRunImportResult dryRunImport(DryRunImportCommand cmd) {
        // Không insert — validate + preview
        // Pipeline 5 bước:
        //   1. Format: required columns có mặt, đúng kiểu
        //   2. Value: price >= 0, code/name not blank
        //   3. Intra-batch duplicate: 2 row cùng code trong file
        //   4. DB duplicate: batch query 1 lần (không loop)
        //   5. Reference: groupCode tồn tại trong DB
        //
        // Return: {validRows, invalidRows, dbDuplicates,
        //          errors: [{rowIndex, column, value, message}], estimatedInsertCount}
    }

    @Transactional
    public BulkImportResult bulkImport(BulkImportCommand cmd) {
        // Tạo ImportSession (sessionId = UUID, status = IN_PROGRESS)
        //
        // skipDuplicate = false:
        //   → Full validation → bất kỳ lỗi → throw ImportValidationException (ALL errors), 0 insert
        //
        // skipDuplicate = true:
        //   → Tách validRows / skippedRows / errorRows
        //   → Insert chỉ validRows qua importRepository.batchInsert()
        //   → Update ImportSession: COMPLETED hoặc PARTIAL
        //
        // Return: {sessionId, inserted, skipped, failed, errors}
        //
        // SPLIT SIGNAL: nhiều định dạng (CSV/Excel/JSON), column mapping linh hoạt
        // → tách ProductImportParserService (Strategy pattern)
    }

    @Transactional(readOnly = true)
    public ImportSessionResult getImportSession(String sessionId) { /* load or 404 */ }

    @Transactional(readOnly = true)
    public List<ImportSessionResult> getImportHistory(String comId, Pageable pageable) { }
}
```

---

### service/catalog/ProductRelationshipService.java

```java
@Service
public class ProductRelationshipService {

    private final ProductRelationshipRepository relationshipRepository;
    private final ProductRepository productRepository;

    @Transactional
    public void addRelationship(AddRelationshipCommand cmd) {
        // Validate: source ≠ target, cùng comId, cả hai ACTIVE
        //
        // Rule theo RelationshipType:
        //   RELATED:    bi-directional auto; không giới hạn số lượng
        //   SUBSTITUTE: cùng category; cyclic detect A→B→C→A → RelationshipCycleException; bi-directional
        //   UPSELL:     target.basePrice > source.basePrice; uni-directional; max 5 per product
        //   CROSSSELL:  không ràng buộc; uni-directional; max 10 per product
        //
        // Duplicate (cùng type + same pair) → bỏ qua, không throw
    }

    @Transactional
    public void removeRelationship(RemoveRelationshipCommand cmd) {
        // RELATED: xóa cả 2 chiều A→B và B→A
        // Khác: uni-directional, xóa chiều được chỉ định
    }

    @Transactional
    public ProductBundleResult createBundle(CreateBundleCommand cmd) {
        // bundleProduct phải ACTIVE
        // items: {productId, quantity, priceOverride?}; không bundle lồng bundle → RelationshipCycleException
        //
        // Bundle pricing (3 mode):
        //   FIXED:      giá cố định cả bundle
        //   CALCULATED: sum(item.effectivePrice × qty) × (1 - discountPct)
        //   COMPONENT:  mỗi item giữ giá riêng
    }

    @Transactional
    public void updateBundleItems(int bundleProductId, List<BundleItemUpdate> updates) {
        // Sau update phải còn ≥ 2 items
    }

    @Transactional(readOnly = true)
    public List<ProductRelationshipResult> getRelationships(RelationshipQuery query) { }

    @Transactional(readOnly = true)
    public List<ProductSummaryResult> getRecommendations(int productId, int limit) {
        // Aggregate related + crosssell + upsell → filter ACTIVE → sort → dedup
        //
        // SPLIT SIGNAL: cần ML score, collaborative filtering, A/B testing
        // → tách ProductRecommendationService (external engine qua circuit breaker)
    }
}
```

---

### service/pricing/ProductPricingService.java

```java
@Service
public class ProductPricingService {

    private static final BigDecimal APPROVAL_THRESHOLD = new BigDecimal("0.20");

    private final ProductRepository productRepository;
    private final ProductPriceHistoryRepository historyRepository;
    private final ProductApprovalRepository approvalRepository;

    @Transactional
    public void updateBasePrice(UpdateBasePriceCommand cmd) {
        // load product → 404; DISCONTINUED → 422
        // pending approval chưa xong → 409
        // % thay đổi > 20% → createApprovalRequest + throw PriceApprovalRequiredException (body: approvalId)
        // ≤ 20% → record history + update price
    }

    @Transactional
    public void approvePriceChange(ApprovePriceChangeCommand cmd) {
        // load pending → 404; approver ≠ requester (không tự duyệt) → 422
        // record history + update price + approve()
        //
        // SPLIT SIGNAL: multi-level approval (L1/L2/L3), SLA tracking (auto-reject sau N ngày)
        // → tách ProductPriceApprovalService
    }

    @Transactional
    public void rejectPriceChange(int productId, String rejectedBy, String reason) {
        // approvalRepository.reject() + historyRepository.record(... "Rejected: {reason}")
    }

    @Transactional
    public void setPriceTiers(SetPriceTiersCommand cmd) {
        // validate: sorted ASC, không overlap, mọi tier price < basePrice, minQty đầu > 1
        // tiers rỗng → xóa toàn bộ tier
    }

    @Transactional(readOnly = true)
    public BigDecimal calculateEffectivePrice(int productId, int quantity) {
        // best-fit tier: minQty <= quantity, lấy tier minQty lớn nhất; không có → trả basePrice
    }

    @Transactional
    public ScheduledPriceResult schedulePriceChange(SchedulePriceChangeCommand cmd) {
        // effectiveAt > now + 1 hour; không có scheduled price khác đang pending
        // > 20% → vẫn cần approval (pending + scheduled)
        //
        // SPLIT SIGNAL: nhiều scheduled changes, rollback, preview timeline
        // → tách ProductScheduledPriceService
    }

    @Transactional(readOnly = true)
    public List<PriceHistoryResult> getPriceHistory(PriceHistoryQuery query) { }
}
```

---

### service/group/ProductGroupService.java

```java
@Service
public class ProductGroupService {

    private final ProductGroupRepository groupRepository;
    private final ProductRepository productRepository;

    @Transactional
    public ProductGroupResult createGroup(CreateGroupCommand cmd) {
        // validate code unique trong comId; parentId tồn tại + cùng comId
        // level = parent.level + 1; path = parent.path + "/" + code
        // validate depth ≤ MAX_DEPTH (5 cấp)
    }

    @Transactional
    public void moveGroup(MoveGroupCommand cmd) {
        // source ≠ target; target không phải con của source → GroupCyclicReferenceException
        // depth sau move ≤ MAX_DEPTH
        // update path + level cho source + tất cả children (LIKE old_path + '%')
        //
        // SPLIT SIGNAL: cây sâu > 5 cấp, nhiều node, recursive update chậm
        // → đổi Materialized Path → Closure Table
        // → tách ProductGroupTreeService với strategy pattern
    }

    @Transactional
    public void mergeGroups(MergeGroupsCommand cmd) {
        // source không có subgroup (phải di chuyển trước)
        // move all products từ source → target; xóa source
    }

    @Transactional(readOnly = true)
    public GroupTreeResult getGroupTree(GroupTreeQuery query) {
        // load flat list → sort by path → build nested tree
        // includeEmpty = false: chỉ trả group có ≥ 1 product ACTIVE
    }

    @Transactional(readOnly = true)
    public GroupStatsResult getGroupStats(int comId, int groupId) {
        // totalProducts (incl. subgroup), activeProducts, directProducts,
        // subgroupCount, avgPrice, minPrice, maxPrice
    }

    @Transactional
    public void assignProducts(AssignProductsCommand cmd) {
        // validate groupId + productIds tồn tại, cùng comId → batch update
    }
}
```

---

## Unit Tests

```
service/catalog/ProductCatalogServiceTest
  @Nested LifecycleTests
    → draftToActive_priceZero_throws422
    → draftToActive_groupNull_throws422
    → draftToActive_happyPath
    → discontinuedToAny_throws422
    → activeToDiscontinued_happyPath
  @Nested CloneMergeTests
    → clone_duplicateCode_throws409
    → merge_sameProduct_throws422
    → merge_discontinuesSource

service/catalog/ProductImportServiceTest
  @Nested DryRunTests
    → detectsIntraBatchDuplicates_noInsert
    → detectsDbDuplicates_noInsert
    → invalidPrice_collectsAllRowErrors
  @Nested BulkImportTests
    → skipFalse_oneError_rollbackAll_zeroInsert
    → skipTrue_insertsOnlyValidRows_skipsRest
    → createsImportSession_returnSessionId

service/catalog/ProductRelationshipServiceTest
  @Nested RelationshipTests
    → related_addedBidirectional
    → upsell_targetPriceLower_throws422
    → upsell_exceeds5_throws422
    → substitute_cyclicChain_throws409
  @Nested BundleTests
    → nestedBundle_throws409
    → calculatedPricing_appliesDiscountCorrectly
    → updateBundleItems_removeUntilOne_throws422

service/pricing/ProductPricingServiceTest
  @Nested BasePriceTests
    → above20Percent_doesNotUpdatePrice_createsApproval
    → alreadyPending_throws409
    → selfApproval_throws422
    → below20Percent_updatesDirectly
  @Nested TierTests
    → unsortedTiers_throws422
    → tierPriceAboveBase_throws422
    → calculateEffectivePrice_bestFitTier
    → calculateEffectivePrice_noTier_returnsBasePrice

service/group/ProductGroupServiceTest
  → moveGroup_targetIsDescendant_throws409
  → moveGroup_updatesAllChildrenPaths
  → createGroup_exceedsMaxDepth_throws422
  → mergeGroups_sourceHasSubgroup_throws422
```

---

## Coding Rules Checklist

| Rule | Kiểm tra |
|------|---------|
| R2 | 5 service classes không import `persistence/` |
| R4 | Tất cả repository là `interface`, tên kết thúc `Repository`; rule `"..repository.."` match đệ quy |
| R7 | `ProductSearchRepository` không có write method |
| R9 | `@Transactional` chỉ ở service layer |
| R10 | Constructor injection |
| R12 | Tất cả field trong service là `final` |
| R13 | Tất cả Command/Query/Result là `record` |
| R14 | Tất cả exception extend `BusinessException` |

---

## Acceptance Criteria (Verify)

1. `mvn test` PASS — tất cả test PASS, ArchUnit R1–R16 PASS.
2. 5 service classes nằm đúng domain sub-package.
3. `ProductCatalogService` sau tách chỉ inject ≤ 2 repository.
4. Tất cả Command/Query/Result là `record`.
5. `dryRunImport` không gọi bất kỳ write method nào.
6. `bulkImport(skipDuplicate=false)` với 1 lỗi → 0 insert, `ImportValidationException` chứa full error list.
7. `addRelationship(SUBSTITUTE)` cyclic A→B→C→A → `RelationshipCycleException`.
8. `changeLifecycle(DISCONTINUED→ACTIVE)` → `InvalidLifecycleTransitionException`.
9. `updateBasePrice` giá tăng > 20% → `PriceApprovalRequiredException`, không update DB.
10. `moveGroup` target là descendant của source → `GroupCyclicReferenceException`.
11. Mọi method có ngưỡng tách đều có comment `// SPLIT SIGNAL:`.
12. Coverage ≥ 80% (JaCoCo).
