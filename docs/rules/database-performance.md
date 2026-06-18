# Database Performance Rules

> Phần này bù khoảng trống mà `performance.md` cố ý loại trừ: template nặng về data
> (multi-datasource MSSQL + PG + ES) nên rule DB là bắt buộc.
> Mọi ví dụ minh họa bằng các bảng trong `docs/DB_TABLE.md`.

---

## 1. Indexing

### 1.1 Quy tắc cơ bản

- Mọi cột dùng trong `WHERE` / `JOIN` / `ORDER BY` thường xuyên phải có index
- **FK columns phải có index** — MSSQL không tự tạo index cho FK (khác PostgreSQL):
  - `product.com_id`, `product_product_group.product_id`, `product_product_group.product_group_id`
  - `product_product_unit.product_id`, `product_product_unit.product_unit_id`
- Cột lọc/sort phổ biến: composite index theo thứ tự **selectivity cao → thấp**

```sql
-- Liquibase example: index cho bảng product
<createIndex indexName="idx_product_comid_active_code" tableName="product">
    <column name="com_id"/>
    <column name="active"/>
    <column name="code"/>
</createIndex>

<createIndex indexName="idx_product_normalized_name" tableName="product">
    <column name="com_id"/>
    <column name="normalized_name"/>
</createIndex>

-- Index FK cho product_product_group
<createIndex indexName="idx_ppg_product_id" tableName="product_product_group">
    <column name="product_id"/>
</createIndex>
```

### 1.2 Full-text search — đẩy sang Elasticsearch

- `LIKE '%keyword%'` trên `name`, `normalized_name` → **KHÔNG dùng**, đẩy sang ES
- ES đã được CDC ngoài đồng bộ — dùng `ProductSearchRepository` cho search
- RDBMS chỉ dùng cho exact match (`code = ?`) hoặc prefix (`code LIKE 'ABC%'`)

### 1.3 Tránh over-index

- Mỗi index tốn chi phí write (INSERT/UPDATE/DELETE chậm hơn)
- Quy tắc: thêm index khi query thực tế chậm, không thêm "phòng thủ"
- Review index định kỳ: xóa index không dùng (MSSQL: `sys.dm_db_index_usage_stats`)

---

## 2. N+1 Query — Cấm tuyệt đối

> N+1 là lỗi phổ biến nhất với JPA. Bắt buộc có test đếm SQL để phát hiện regression.

### 2.1 Pattern N+1 và cách fix

```java
// BAD — N+1: load Product rồi lặp lấy ProductGroup từng cái
List<ProductJpaEntity> products = productJpaRepo.findByComId(comId);
for (ProductJpaEntity p : products) {
    p.getProductGroups(); // lazy load → N query riêng
}

// GOOD — fetch join trong 1 query
@Query("SELECT p FROM ProductJpaEntity p LEFT JOIN FETCH p.productGroups WHERE p.comId = :comId")
List<ProductJpaEntity> findByComIdWithGroups(@Param("comId") int comId);

// HOẶC — @EntityGraph
@EntityGraph(attributePaths = {"productGroups", "productUnits"})
List<ProductJpaEntity> findByComId(int comId);
```

### 2.2 Batch fetch size — fallback cho lazy load không tránh được

```yaml
# application.yml
spring.jpa.properties:
  hibernate.default_batch_fetch_size: 100
```

Khi lazy load không thể tránh, Hibernate gom thành `WHERE id IN (?, ?, ...)` thay vì N query riêng.

### 2.3 Projection — chỉ lấy field cần thiết

```java
// BAD — load full entity khi chỉ cần 3 field
List<ProductJpaEntity> products = productJpaRepo.findAll();
return products.stream().map(p -> new ProductSummaryResult(p.getId(), p.getCode(), p.getName())).toList();

// GOOD — projection query
@Query("SELECT new com.company.boilerplate.service.result.catalog.ProductSummaryResult(p.id, p.code, p.name) " +
       "FROM ProductJpaEntity p WHERE p.comId = :comId AND p.active = true")
List<ProductSummaryResult> findSummariesByComId(@Param("comId") int comId);
```

### 2.4 Test đếm SQL — bắt buộc

Dùng `datasource-proxy` hoặc Hibernate statistics để đếm query, fail nếu vượt ngưỡng:

```java
// Trong integration test
@Test
void getProductWithGroups_shouldNotTriggerNPlusOne() {
    // Arrange: tạo 10 products, mỗi product có 3 groups

    SQLStatementCountValidator.reset();

    // Act
    List<ProductResult> results = productCatalogService.findByComId(1);

    // Assert: chỉ 1 query (fetch join), không phải 11
    assertSelectCount(1);
}
```

---

## 3. Bulk Insert / Update

### 3.1 Quyết định PK — int identity (BẮT BUỘC giữ nguyên)

> **Đây là quyết định chốt, KHÔNG đổi sang SEQUENCE.**

- MSSQL: `IDENTITY(1,1)`
- PostgreSQL: `GENERATED ALWAYS AS IDENTITY`
- Khai báo trong JPA: `@GeneratedValue(strategy = GenerationType.IDENTITY)`

### 3.2 Hệ quả với Hibernate batch insert

Với `GenerationType.IDENTITY`, Hibernate **không thể gom JDBC batch insert** vì mỗi insert cần round-trip để lấy ID sinh ra.
`hibernate.jdbc.batch_size` chỉ có hiệu quả với **batch UPDATE/DELETE** và khi save entity đã có ID.

### 3.3 Quy tắc bulk insert BẮT BUỘC

```java
// BAD — loop save() → N round-trips
for (BulkImportRow row : rows) {
    productRepository.save(row.toCommand()); // N queries
}

// GOOD — JdbcTemplate.batchUpdate → 1 batch round-trip
@Repository
public class ProductImportRepository {

    private final JdbcTemplate jdbcTemplate;

    public int[] batchInsert(List<CreateProductCommand> commands) {
        String sql = """
            INSERT INTO product (com_id, code, name, normalized_name, price, active, lifecycle_state)
            VALUES (?, ?, ?, ?, ?, 1, 'DRAFT')
            """;

        return jdbcTemplate.batchUpdate(sql, commands, commands.size(),
            (ps, cmd) -> {
                ps.setInt(1, cmd.comId());
                ps.setString(2, cmd.code());
                ps.setString(3, cmd.name());
                ps.setString(4, normalizeProductName(cmd.name()));
                ps.setBigDecimal(5, cmd.price());
            });
    }
}
```

### 3.4 Batch update qua JPA

Khi cần update nhiều entity qua JPA (không phải bulk insert):

```java
// Chia chunk + flush/clear tránh phình persistence context
@Transactional
public void batchUpdateStatus(List<Integer> productIds, LifecycleState newState) {
    int chunkSize = 100;
    for (int i = 0; i < productIds.size(); i += chunkSize) {
        List<Integer> chunk = productIds.subList(i, Math.min(i + chunkSize, productIds.size()));
        chunk.forEach(id -> {
            ProductJpaEntity entity = entityManager.find(ProductJpaEntity.class, id);
            entity.setLifecycleState(newState);
        });
        entityManager.flush();   // gửi batch update
        entityManager.clear();   // giải phóng persistence context
    }
}
```

### 3.5 Cấu hình batch cho UPDATE/DELETE

```yaml
spring.jpa.properties:
  hibernate.jdbc.batch_size: 50
  hibernate.order_inserts: true    # gom insert cùng entity type
  hibernate.order_updates: true    # gom update cùng entity type
  hibernate.jdbc.fetch_size: 100   # fetch size cho SELECT
```

---

## 4. Connection Pool — 4 Pool HikariCP

### 4.1 Cấu trúc 4 pool độc lập

```
mssql-primary    → read-write, MSSQL Server
mssql-secondary  → read-only replica, MSSQL Server
pg-primary       → read-write, PostgreSQL
pg-secondary     → read-only replica, PostgreSQL
```

### 4.2 Sizing theo công thức

```
pool_size = (core_count × 2) + effective_spindle_count
```

Ví dụ: 4 cores, SSD (spindle = 1) → `pool_size = 4 × 2 + 1 = 9`. Đo lại thực tế và điều chỉnh.
Secondary pool thường lớn hơn primary vì read traffic cao hơn.

### 4.3 Cấu hình chuẩn

```yaml
app.datasource:
  mssql:
    primary:
      url: ${MSSQL_PRIMARY_URL}
      hikari:
        maximum-pool-size: 20
        minimum-idle: 5
        connection-timeout: 30000          # 30s — throw nếu không lấy được connection
        max-lifetime: 1800000              # 30 phút — < DB/firewall timeout
        leak-detection-threshold: 60000   # 1 phút — cảnh báo connection leak
        pool-name: mssql-primary
    secondary:
      url: ${MSSQL_SECONDARY_URL}
      hikari:
        maximum-pool-size: 30              # lớn hơn primary vì nhiều read hơn
        minimum-idle: 5
        read-only: true
        pool-name: mssql-secondary
  postgresql:
    primary:
      url: ${PG_PRIMARY_URL}
      hikari:
        maximum-pool-size: 20
        leak-detection-threshold: 60000
        pool-name: pg-primary
    secondary:
      url: ${PG_SECONDARY_URL}
      hikari:
        maximum-pool-size: 30
        read-only: true
        pool-name: pg-secondary
```

### 4.4 LazyConnectionDataSourceProxy — BẮT BUỘC

```java
@Configuration
public class DataSourceConfig {

    @Bean
    @Primary
    public DataSource dataSource(...) {
        TenantReadWriteRoutingDataSource routing = new TenantReadWriteRoutingDataSource();
        routing.setTargetDataSources(Map.of(
            "mssql-primary",   mssqlPrimaryDs,
            "mssql-secondary", mssqlSecondaryDs,
            "pg-primary",      pgPrimaryDs,
            "pg-secondary",    pgSecondaryDs
        ));
        routing.afterPropertiesSet();

        // BẮT BUỘC — nếu không, connection acquire TRƯỚC khi Spring set readOnly flag
        // → isCurrentTransactionReadOnly() luôn false → routing sai → secondary không được dùng
        return new LazyConnectionDataSourceProxy(routing);
    }
}
```

**Lỗi phổ biến nếu thiếu `LazyConnectionDataSourceProxy`:**
`@Transactional(readOnly = true)` không route sang secondary — mọi query đều vào primary.

---

## 5. Transaction & Query Optimization

### 5.1 Quy tắc transaction

```java
// Read-only query — BẮT BUỘC đánh dấu readOnly (route sang secondary + tắt dirty checking)
@Transactional(readOnly = true)
public ProductResult getProductById(int id) { ... }

@Transactional(readOnly = true)
public Page<ProductSearchResult> search(ProductQuery query, Pageable pageable) { ... }

// Write — default @Transactional (route sang primary)
@Transactional
public ProductResult createProduct(CreateProductCommand cmd) { ... }
```

**Cấm gọi external service trong transaction:**

```java
// BAD — gọi external API khi đang giữ DB connection
@Transactional
public void createProduct(CreateProductCommand cmd) {
    productRepository.save(cmd);
    externalInventoryClient.reserve(cmd.productId()); // giữ connection trong khi gọi HTTP!
}

// GOOD — gọi external SAU commit
@Transactional
public void createProduct(CreateProductCommand cmd) {
    productRepository.save(cmd);
    eventPublisher.publishEvent(new ProductCreatedEvent(cmd.productId()));
    // inventoryClient.reserve() gọi trong @TransactionalEventListener AFTER_COMMIT
}
```

### 5.2 Pagination — bắt buộc

```java
// CẤM — trả toàn bộ dữ liệu
List<ProductJpaEntity> findByComId(int comId); // toàn bộ

// GOOD — Spring Data Pageable
Page<ProductJpaEntity> findByComId(int comId, Pageable pageable);

// Keyset pagination khi offset lớn (tránh OFFSET chậm)
@Query("""
    SELECT p FROM ProductJpaEntity p
    WHERE p.comId = :comId AND p.id > :lastId
    ORDER BY p.id
    LIMIT :limit
    """)
List<ProductJpaEntity> findByComIdAfter(@Param("comId") int comId,
                                         @Param("lastId") int lastId,
                                         @Param("limit") int limit);
```

### 5.3 Statement timeout

```yaml
# application-dev.yml — bắt slow query sớm
spring.jpa.properties:
  jakarta.persistence.query.timeout: 5000   # 5s — throw nếu query chậm hơn
```

```yaml
# HikariCP — statement timeout ở JDBC layer
app.datasource.mssql.primary.hikari:
  connection-init-sql: "SET QUERY_GOVERNOR_COST_LIMIT 10000"  # MSSQL
```

### 5.4 Replication lag — read-after-write

> Secondary có thể chậm hơn primary vài milliseconds. **KHÔNG dùng secondary cho "read-after-write"**.

```java
// BAD — save xong đọc lại ngay từ secondary → có thể lấy data cũ
@Transactional
public ProductResult createAndReturn(CreateProductCommand cmd) {
    productRepository.save(cmd); // ghi primary
    return productRepository.findById(cmd.id()); // đọc secondary → lag!
}

// GOOD — đọc từ primary ngay sau write (transaction chưa commit vẫn dùng primary)
@Transactional
public ProductResult createAndReturn(CreateProductCommand cmd) {
    return productRepository.save(cmd); // trả result từ entity vừa save — không query thêm
}
```

---

## 6. EntityManager Query Types — Chọn đúng loại

> Chọn sai loại query không gây bug nhưng gây lãng phí tài nguyên hoặc code khó maintain.
> Rule ngắn: **đọc ít field → dùng constructor expression; query phức tạp DB-specific → NativeQuery; đủ field + cần update → TypedQuery\<Entity\>**.

### 6.1 TypedQuery\<Entity\>

```java
entityManager.createQuery(
    "SELECT p FROM ProductJpaEntity p WHERE p.comId = :comId", ProductJpaEntity.class)
```

**Load toàn bộ entity vào persistence context** — dirty tracking, 1st-level cache hoạt động.

| Điểm mạnh | Điểm yếu |
|---|---|
| Type-safe, full field | SELECT * dù chỉ cần 3 field |
| Dirty tracking → update ngay | Overhead persistence context |
| Lazy association hoạt động | Không phù hợp read-only volume lớn |

**Dùng khi**: cần update/merge entity sau khi load, cần lazy association, logic đơn giản.

---

### 6.2 Constructor Expression (DTO projection) — Ưu tiên cho read-only

```java
entityManager.createQuery(
    "SELECT new com.company.boilerplate.application.catalog.result.ProductResult("
        + "p.id, p.comId, p.code, p.name, p.normalizedName, p.basePrice, p.groupId, p.lifecycleState"
        + ") FROM ProductJpaEntity p WHERE p.comId = :comId",
    ProductResult.class)
```

**Không vào persistence context** — chỉ SELECT đúng column, trả thẳng ra record/DTO.

| Điểm mạnh | Điểm yếu |
|---|---|
| Chỉ SELECT column cần thiết | Phải có constructor khớp đúng thứ tự |
| Không dirty tracking → nhẹ hơn | Thêm/bớt field phải sửa cả query lẫn constructor |
| Portable JPQL | Không thể update entity sau khi load |

**Dùng khi**: read-only query trả về DTO/record, không cần update, volume trung bình đến lớn.
Đây là **pattern ưu tiên** cho mọi query `findBy*` không cần write-back.

---

### 6.3 Tuple

```java
entityManager.createQuery(
    "SELECT p.id, p.code, p.name FROM ProductJpaEntity p WHERE p.comId = :comId", Tuple.class)
```

**Truy xuất**: `tuple.get("code", String.class)` hoặc `tuple.get(1, String.class)` (by index).

| Điểm mạnh | Điểm yếu |
|---|---|
| Chỉ SELECT column cần thiết | Verbose khi mapping ra record/DTO |
| Linh hoạt khi chưa có DTO cố định | Dễ sai index khi thêm/bớt column |
| Không persistence context | Ít type-safe hơn constructor expression |

**Dùng khi**: ad-hoc query trong tool/report nội bộ, hoặc khi DTO chưa được định nghĩa và không muốn tạo class chỉ để map. Trong application code chuẩn, **ưu tiên constructor expression thay Tuple**.

---

### 6.4 NativeQuery

```java
// Không map entity
Query q = entityManager.createNativeQuery(
    "SELECT id, code, base_price FROM product WHERE com_id = ? AND base_price BETWEEN ? AND ?");
q.setParameter(1, comId);
// Trả Object[] — phải tự cast

// Map vào entity
Query q = entityManager.createNativeQuery(
    "SELECT * FROM product WHERE com_id = ?", ProductJpaEntity.class);

// Map vào DTO qua @SqlResultSetMapping
Query q = entityManager.createNativeQuery(
    "SELECT id, code FROM product WHERE ...", "ProductSummaryMapping");
```

| Điểm mạnh | Điểm yếu |
|---|---|
| SQL tối ưu tay, DB-specific syntax | Không portable (MSSQL vs PG syntax khác) |
| Window function, CTE, PIVOT, hint | Object[] không type-safe, dễ lỗi cast |
| Không qua JPQL parser | `@SqlResultSetMapping` verbose, dễ lỗi |

**Dùng khi**:
- Query dùng cú pháp DB-specific không có trong JPQL: `ROW_NUMBER()`, `PIVOT`, query hint (`WITH (NOLOCK)`)
- CTE (`WITH ... AS (...)`) phức tạp mà JPQL không hỗ trợ
- Tối ưu execution plan cụ thể bằng tay

**KHÔNG dùng** chỉ vì "quen viết SQL" — constructor expression đã đủ cho 90% trường hợp đọc dữ liệu.

---

### 6.5 Bảng quyết định nhanh

| Tình huống | Chọn |
|---|---|
| Query rồi **update** entity | `TypedQuery<Entity>` |
| Read-only, trả DTO/record, field cố định | Constructor expression |
| Read-only, field chưa cố định / ad-hoc | `Tuple` |
| Cần cú pháp DB-specific / window function / CTE | `NativeQuery` |
| Bulk INSERT hiệu năng cao | `saveAll()` (JPA) — chấp nhận overhead với IDENTITY PK |

---

### 6.6 Lưu ý khi mix trong cùng transaction

Khi dùng `TypedQuery<Entity>` rồi sau đó dùng `@Modifying @Query` (JPQL bulk update) trong cùng transaction:

```java
// TypedQuery load entity vào persistence context
ProductJpaEntity e = entityManager.createQuery(..., ProductJpaEntity.class)
    .getSingleResult(); // cached

// JPQL bulk update bypass persistence context
jpaRepository.updateBasePrice(e.getId(), newPrice); // UPDATE thẳng DB

// e.getBasePrice() vẫn là giá CŨ — 1st-level cache không biết
```

**Fix**: gọi `entityManager.refresh(e)` sau bulk update, hoặc tách thành transaction riêng biệt.
Constructor expression và NativeQuery (không map entity) **không bị vấn đề này** vì không vào persistence context.

---

## Checklist Review PR — Database

Dùng khi review PR có migration Liquibase, query mới, hoặc thay đổi entity:

### Migration / Schema
- [ ] Liquibase changelog có index cho FK columns không?
- [ ] Index composite đúng thứ tự selectivity?
- [ ] Không over-index (mọi index phải có query cụ thể dùng)?
- [ ] PK vẫn là `int identity` (IDENTITY/GENERATED ALWAYS AS IDENTITY)?

### Query / Entity
- [ ] Association mặc định là `LAZY`?
- [ ] Khi cần quan hệ: dùng `JOIN FETCH` hoặc `@EntityGraph`?
- [ ] List API có `Pageable`? Default page size ≤ 50?
- [ ] Không `LIKE '%keyword%'` trên RDBMS — dùng ES thay thế?
- [ ] Read-only query dùng constructor expression thay `TypedQuery<Entity>`?
- [ ] `NativeQuery` chỉ dùng khi có cú pháp DB-specific thực sự cần — không dùng vì "quen SQL"?
- [ ] Mix `TypedQuery<Entity>` + JPQL bulk update trong cùng transaction: có `entityManager.refresh()` sau update?

### Bulk Operation
- [ ] Không loop `repository.save()` cho bulk → dùng `JdbcTemplate.batchUpdate`?
- [ ] Batch update qua JPA có `flush()/clear()` định kỳ không?

### Transaction
- [ ] Read-only method có `@Transactional(readOnly = true)`?
- [ ] Không gọi external API/MQ bên trong `@Transactional`?
- [ ] Không read-after-write từ secondary ngay sau write?

### Connection Pool
- [ ] `LazyConnectionDataSourceProxy` vẫn wrapping routing datasource?
- [ ] Thêm datasource mới phải thêm vào cả 4 pool map?
