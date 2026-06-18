# STEP-04: Persistence — JPA Entity + 4-pool Multi-datasource Routing + Liquibase + ES

## Mục tiêu

Implement toàn bộ lớp persistence cho module `Product`:
- JPA entities (1 bộ dùng chung MSSQL + PG — Phase 1)
- 4 HikariCP pool độc lập + `LazyConnectionDataSourceProxy` + `TenantReadWriteRoutingDataSource`
- `TenantContext` ThreadLocal (routing key + cleanup)
- `ProductRelationalRepository` implements `ProductRepository` (entity ↔ Result mapping nội bộ)
- `ProductEsRepository` implements `ProductSearchRepository` (Elasticsearch, read-only)
- Liquibase changelogs — schema cho MSSQL và PostgreSQL
- `DataSourceConfig` Spring configuration bean

Sau bước này: application service → repository interface → DB routing hoạt động đúng theo tenant × readOnly.

---

## ADR ràng buộc

| ADR | Quyết định liên quan |
|-----|---------------------|
| ADR-0002 | 4 pool (mssql-primary, mssql-secondary, pg-primary, pg-secondary); `LazyConnectionDataSourceProxy` BẮT BUỘC; routing = `tenant + readOnly`; repository trả Result không trả entity |
| ADR-0003 | Tách write repo (`infrastructure.relational`) vs search repo (`infrastructure.search`) |
| ADR-0004 | ES read-only — không có write method trong `infrastructure.search` |
| ADR-0007 | PK `int identity`; bulk insert dùng `JdbcTemplate.batchUpdate`, không loop `save()` |
| ADR-0010 | Integration test với shared instances, không Testcontainers |
| ADR-0011 | R3 (infrastructure không import presentation), R5 (relational impl trong infrastructure.relational), R6 (ES impl trong infrastructure.search), R7 (search read-only) |

---

## Prerequisite

- STEP-02 (domain repository interfaces: `domain/{context}/repository/`, Command, Result)
- STEP-03 (`ProductEntityMapper` placeholder trong `infrastructure/relational/mapper/`)

---

## Files cần tạo

```
src/main/java/com/company/boilerplate/
├── infrastructure/
│   ├── relational/
│   │   ├── entity/
│   │   │   ├── ProductJpaEntity.java               ← @Entity, int identity PK
│   │   │   ├── ProductGroupJpaEntity.java           ← cây phân cấp, parent_id, path
│   │   │   ├── ProductUnitJpaEntity.java
│   │   │   ├── ProductProductGroupJpaEntity.java    ← @Embeddable many-to-many
│   │   │   └── ProductProductUnitJpaEntity.java
│   │   ├── ProductRelationalRepository.java         ← implements domain/catalog/repository/ProductRepository
│   │   ├── mapper/
│   │   │   └── ProductEntityMapper.java             ← @Mapper MapStruct (nội bộ infrastructure)
│   │   └── routing/
│   │       ├── TenantContext.java                   ← ThreadLocal, PHẢI clear sau request
│   │       └── TenantReadWriteRoutingDataSource.java ← extends AbstractRoutingDataSource
│   └── search/
│       ├── document/
│       │   └── ProductDocument.java                 ← ES document mapping
│       └── ProductEsRepository.java                 ← implements domain/search/repository/ProductSearchRepository
└── config/
    └── DataSourceConfig.java                        ← 4 HikariCP pools + LazyProxy + EMF

src/main/resources/db/changelog/
├── db.changelog-master.xml                          ← include chung + per-DB
├── common/
│   ├── 001-create-product-tables.xml                ← CREATE TABLE (syntax trung tính)
│   └── 002-create-indexes.xml
├── mssql/
│   └── 001-mssql-specific.xml                       ← IDENTITY, nvarchar, v.v.
└── postgresql/
    └── 001-pg-specific.xml                          ← SERIAL/IDENTITY, varchar, v.v.
```

---

## Chi tiết thực hiện

### JPA Entities (Phase 1 — 1 bộ chung)

**`ProductJpaEntity`**:
- `@Entity @Table(name = "product")`
- `@Id @GeneratedValue(strategy = GenerationType.IDENTITY) int id`
- Fields: `comId`, `code`, `name`, `normalizedName`, `price`, `active`, `status`
- Audit: `createdBy`, `updatedBy`, `createdAt` (`@CreatedDate`), `updatedAt` (`@LastModifiedDate`) qua `@EntityListeners(AuditingEntityListener.class)`
- Association `@OneToMany` → **LAZY** (default)
- **Không expose ra ngoài `infrastructure/`** (ArchUnit R2, R3)

**`ProductGroupJpaEntity`**: `id`, `comId`, `code`, `name`, `parentId`, `level`, `path` (materialized path)

### TenantContext

```java
public class TenantContext {
    private static final ThreadLocal<String> TENANT = new ThreadLocal<>();

    public static void set(String tenant) { TENANT.set(tenant); }
    public static String get() { return TENANT.get(); }

    // BẮT BUỘC gọi trong Filter/Interceptor afterCompletion — tránh leak qua thread pool
    public static void clear() { TENANT.remove(); }
}
```

### TenantReadWriteRoutingDataSource

```java
public class TenantReadWriteRoutingDataSource extends AbstractRoutingDataSource {
    @Override
    protected Object determineCurrentLookupKey() {
        String tenant = Optional.ofNullable(TenantContext.get()).orElse("mssql");
        boolean readOnly = TransactionSynchronizationManager.isCurrentTransactionReadOnly();
        return tenant + (readOnly ? "-secondary" : "-primary");
        // keys: mssql-primary | mssql-secondary | pg-primary | pg-secondary
    }
}
```

### DataSourceConfig

```java
@Configuration
public class DataSourceConfig {

    // Tạo 4 HikariDataSource từ app.datasource.* properties
    // Set target datasources: Map.of("mssql-primary", ds1, "mssql-secondary", ds2, ...)
    // routing.afterPropertiesSet()
    // return new LazyConnectionDataSourceProxy(routing)  ← BẮT BUỘC (ADR-0002)

    // EntityManagerFactory dùng routingDataSource
    // JpaTransactionManager dùng EMF
    // Liquibase bean trỏ tới primary datasource
}
```

**Lưu ý:** `@Primary` bean `DataSource` là `LazyConnectionDataSourceProxy`. Spring Boot autoconfigure JPA phải bị **disable** (`@SpringBootApplication(exclude = {DataSourceAutoConfiguration.class, HibernateJpaAutoConfiguration.class})`) và cấu hình thủ công.

### ProductRelationalRepository

```java
@Repository
public class ProductRelationalRepository implements ProductRepository {
    private final JpaRepository<ProductJpaEntity, Integer> jpaRepo;
    private final ProductEntityMapper mapper;
    private final JdbcTemplate jdbcTemplate;

    @Override
    public ProductResult save(CreateProductCommand command) {
        ProductJpaEntity entity = mapper.toEntity(command);
        ProductJpaEntity saved = jpaRepo.save(entity);
        return mapper.toResult(saved);
    }

    @Override
    public Optional<ProductResult> findById(int id) {
        return jpaRepo.findById(id).map(mapper::toResult);
    }
    // Entity KHÔNG bao giờ ra ngoài class này
}
```

**Bulk insert** (ADR-0007): khi cần bulk import dùng `jdbcTemplate.batchUpdate(sql, batchArgs)` thay vì loop `save()`.

### ProductEsRepository

```java
@Repository
public class ProductEsRepository implements ProductSearchRepository {
    private final ElasticsearchClient esClient;

    @Override
    public Page<ProductSearchResult> search(ProductQuery query, Pageable pageable) {
        // Dùng official co.elastic.clients:elasticsearch-java
        // Tạo SearchRequest, execute, map hits → ProductSearchResult
        // KHÔNG có save/delete/update — R7 enforce
    }
}
```

### Liquibase Changelogs

- `db.changelog-master.xml`: `<include file="common/001-create-product-tables.xml"/>` + per-DB includes với `<preconditions dbms="mssql">` / `<preconditions dbms="postgresql">`
- Index bắt buộc: FK columns (`product_id`, `product_group_id`), filter columns (`com_id`, `code`, `active`, `normalized_name`)
- PK: MSSQL dùng `IDENTITY(1,1)`, PG dùng `GENERATED ALWAYS AS IDENTITY`

---

## Coding Rules Checklist

| Rule | Kiểm tra |
|------|---------|
| R2 | `ProductRelationalRepository` không bị import bởi application service (interface boundary) |
| R3 | `infrastructure/` không import `presentation/` |
| R5 | `ProductRelationalRepository` nằm trong `infrastructure.relational` |
| R6 | `ProductEsRepository` nằm trong `infrastructure.search` |
| R7 | `ProductEsRepository` / `ProductDocument` không có method write/delete |
| R10 | `DataSourceConfig`, `ProductRelationalRepository` dùng constructor injection |
| R11 | Logger `private static final` trong mọi class có log |
| ADR-0002 | `LazyConnectionDataSourceProxy` wraps routing datasource — verify trong `DataSourceConfig` |
| ADR-0007 | Không dùng loop `repository.save()` cho bulk — dùng `JdbcTemplate.batchUpdate` |

---

## Acceptance Criteria (Verify)

1. `mvn compile` PASS — entity classes compile, MapStruct generates `ProductEntityMapperImpl`.
2. `DataSourceConfig` có bean `DataSource` là `LazyConnectionDataSourceProxy`.
3. `TenantReadWriteRoutingDataSource.determineCurrentLookupKey()` trả đúng 4 keys.
4. `ProductEsRepository` không có method nào match write pattern — ArchUnit R7 PASS.
5. `ProductRelationalRepository` nằm trong `infrastructure.relational` — ArchUnit R5 PASS.
6. `ProductEsRepository` nằm trong `infrastructure.search` — ArchUnit R6 PASS.
7. Liquibase changelogs tạo đầy đủ bảng với FK và indexes.
8. (Integration test) Routing `@Transactional(readOnly=true)` → secondary pool; `@Transactional` → primary pool.
9. `TenantContext.clear()` được gọi trong `afterCompletion` — không để leak.
