# ADR-0201: Multi-datasource MSSQL + PostgreSQL, routing theo tenant và read/write

- Status: Accepted
- Date: 2026-06-15
- Deciders: Technical Leader + team

## Context

Hệ thống phục vụ hai nhóm khách hàng:
- **KH cũ**: dữ liệu trên **MSSQL Server**.
- **KH mới**: dữ liệu trên **PostgreSQL**.

Mỗi DB có **primary** (read-write) và **secondary** (read-only replica) — tổng cộng **4 server**.
Cần routing đúng server theo hai chiều độc lập:
1. **Tenant axis**: KH cũ → MSSQL, KH mới → PG.
2. **Read/Write axis**: write + read-by-id → primary; read-only list/aggregate → secondary.

Schema ban đầu giống nhau giữa hai DB, nhưng theo thời gian có thể **phân kỳ**. Thiết kế phải xử lý
được cả hai giai đoạn mà không sửa Service.

## Decision

### Nguyên tắc cốt lõi

**Repository interface trả `Result`, không trả entity:**
- JPA Entity là **chi tiết nội bộ** của `infrastructure/` — chỉ tồn tại bên trong impl, không ra ngoài.
- Application service nhận `ProductResult` (record trung tính), không biết entity nào, không biết DB nào.
- Khi schema MSSQL và PG phân kỳ: chỉ `infrastructure/` thay đổi — application service không đụng.

---

### Ma trận routing — 4 datasource key

| Tenant | `@Transactional` | DataSource key | Server |
|---|---|---|---|
| KH cũ (MSSQL) | `readOnly=false` (default) | `mssql-primary` | MSSQL Primary |
| KH cũ (MSSQL) | `readOnly=true` | `mssql-secondary` | MSSQL Secondary |
| KH mới (PG) | `readOnly=false` (default) | `pg-primary` | PG Primary |
| KH mới (PG) | `readOnly=true` | `pg-secondary` | PG Secondary |

Routing key = `tenant + "-" + (readOnly ? "secondary" : "primary")`.

---

### Cơ chế routing (Giai đoạn 1 — schema giống nhau)

```
TenantContext (ThreadLocal)     TransactionSynchronizationManager
   tenant = "mssql"               isCurrentTransactionReadOnly() = true
         └─────────────────┬───────────────────────┘
                           ▼
             TenantReadWriteRoutingDataSource
             extends AbstractRoutingDataSource
             determineCurrentLookupKey() → "mssql-secondary"
                           │
         ┌─────────────────┼──────────────────────────────┐
         ▼                 ▼                  ▼            ▼
   mssql-primary   mssql-secondary    pg-primary    pg-secondary
   HikariCP pool   HikariCP pool      HikariCP pool HikariCP pool
```

**Quan trọng — `LazyConnectionDataSourceProxy`:**
`AbstractRoutingDataSource` phải được bọc trong `LazyConnectionDataSourceProxy`. Nếu không, connection
được acquire **trước** khi Spring set `readOnly` flag lên transaction → `isCurrentTransactionReadOnly()`
luôn trả `false` → routing sai sang primary.

```java
@Bean
public DataSource routingDataSource(...) {
    TenantReadWriteRoutingDataSource routing = new TenantReadWriteRoutingDataSource();
    routing.setTargetDataSources(Map.of(
        "mssql-primary",   mssqlPrimaryDs,
        "mssql-secondary", mssqlSecondaryDs,
        "pg-primary",      pgPrimaryDs,
        "pg-secondary",    pgSecondaryDs
    ));
    routing.setDefaultTargetDataSource(mssqlPrimaryDs);
    routing.afterPropertiesSet();
    return new LazyConnectionDataSourceProxy(routing); // BẮT BUỘC
}

public class TenantReadWriteRoutingDataSource extends AbstractRoutingDataSource {
    @Override
    protected Object determineCurrentLookupKey() {
        String tenant = TenantContext.get();          // "mssql" | "postgresql"
        boolean readOnly = TransactionSynchronizationManager.isCurrentTransactionReadOnly();
        return tenant + (readOnly ? "-secondary" : "-primary");
    }
}
```

**Cách dùng trong application service:**
```java
// → routes tới primary (write)
@Transactional
public ProductResult createProduct(CreateProductCommand cmd) { ... }

// → routes tới secondary (read-only replica)
@Transactional(readOnly = true)
public ProductResult getProductById(int id) { ... }

// → routes tới secondary (read-only replica)
@Transactional(readOnly = true)
public Page<ProductResult> listProducts(ProductQuery query) { ... }
```

**HikariCP: 4 pool độc lập, sizing theo vai trò:**
```yaml
app.datasource:
  mssql:
    primary:
      url: jdbc:sqlserver://mssql-primary:1433;databaseName=...
      hikari: { maximum-pool-size: 20, minimum-idle: 5, connection-timeout: 3000,
                max-lifetime: 1800000, leak-detection-threshold: 60000 }
    secondary:
      url: jdbc:sqlserver://mssql-secondary:1433;databaseName=...
      hikari: { maximum-pool-size: 30, minimum-idle: 5, read-only: true,
                connection-timeout: 3000, max-lifetime: 1800000 }
  postgresql:
    primary:
      url: jdbc:postgresql://pg-primary:5432/...
      hikari: { maximum-pool-size: 20, minimum-idle: 5, connection-timeout: 3000,
                max-lifetime: 1800000, leak-detection-threshold: 60000 }
    secondary:
      url: jdbc:postgresql://pg-secondary:5432/...
      hikari: { maximum-pool-size: 30, minimum-idle: 5, read-only: true,
                connection-timeout: 3000, max-lifetime: 1800000 }
```

> Secondary pool thường lớn hơn primary vì read traffic cao hơn write.
> `read-only: true` trên HikariCP pool báo cho JDBC driver biết — một số driver tối ưu thêm.

---

### Giai đoạn 2 — Schema phân kỳ (lộ trình khi cần)

Khi MSSQL và PG cần schema khác nhau: tách entity package, 2 `EntityManagerFactory` riêng, mỗi EMF
quét đúng entity package của mình. `ProductRelationalRepository` trở thành delegator:

```
infrastructure/relational/
  mssql/
    entity/ProductMssqlJpaEntity.java
    ProductMssqlJpaRepository.java      ← Spring Data JPA (nội bộ)
  postgresql/
    entity/ProductPgJpaEntity.java
    ProductPgJpaRepository.java         ← Spring Data JPA (nội bộ)
  ProductRelationalRepository.java      ← implements domain/catalog/repository/ProductRepository (delegator)
                                           đọc TenantContext → gọi đúng nội bộ repo
                                           mapping entity → Result nội bộ
  routing/
    TenantReadWriteRoutingDataSource.java  ← routing theo TenantContext
tenant/
    TenantContext.java                  ← vẫn dùng ThreadLocal như giai đoạn 1
```

Routing read/write vẫn dùng `@Transactional(readOnly)` + riêng từng `EntityManagerFactory` config
primary/secondary datasource của mình.

---

### Migration path

| Giai đoạn | Schema | Routing tại | Entity sets | Service thay đổi? | Datasource keys |
|---|---|---|---|---|---|
| 1 (hiện tại) | Giống nhau | DataSource (LazyProxy + AbstractRouting) | 1 | Không | 4 keys |
| 2 (khi phân kỳ) | Khác nhau | Repository (delegator) | 2 | **Không** | 4 keys |

---

### Bất biến (không thay đổi dù giai đoạn nào)

- `ProductRepository` interface (trong `domain/catalog/repository/`) nhận Command/primitive, trả Result — không đổi.
- Application service không import bất cứ gì từ `infrastructure/`.
- JPA Entity không ra khỏi `infrastructure/`.
- `TenantContext` phải set ở mọi entrypoint (REST/gRPC/MQ) qua interceptor trong `config/tenant/` và **PHẢI clear sau mỗi request** (tránh leak).
- Mỗi request chỉ chạm đúng 1 RDBMS — tránh distributed transaction.
- `@Transactional(readOnly = true)` trên **mọi** method chỉ đọc — không chỉ để routing mà còn tối ưu JPA dirty-checking.

## Consequences

**Tích cực:**
- Read traffic được phân tải sang secondary — primary chỉ nhận write.
- Thêm secondary không sửa Service hay business logic.
- `@Transactional(readOnly = true)` làm rõ intent của từng method → cả routing lẫn code review đều dễ hơn.
- Lộ trình rõ ràng khi schema phân kỳ mà không refactor Service.

**Tiêu cực / rủi ro:**
- **Replication lag**: secondary có thể chậm hơn primary vài millisecond → không dùng secondary cho "read-after-write" trong cùng transaction.
- **4 pool cần sizing đúng**: tổng connection = primary_pool + secondary_pool; quá lớn → thrash DB.
- **`LazyConnectionDataSourceProxy` bắt buộc** — thiếu là routing read/write sai; dễ bị bỏ qua khi setup.
- `TenantContext` leak qua thread pool nếu không clear → sai DB + sai tenant (rủi ro nghiêm trọng).
- Giai đoạn 2: 2 `EntityManagerFactory` — cấu hình Spring Data JPA phức tạp hơn.

## Alternatives considered

- **Portability (1 DB/deployment)**: loại vì không đáp ứng phục vụ đồng thời KH cũ/mới.
- **Entity nhân đôi ngay từ đầu**: không cần thiết khi schema còn giống nhau.
- **Repository trả entity**: loại vì Service bị phụ thuộc cấu trúc DB.
- **Không có secondary**: loại vì on-premise thường cấu hình HA với replica; không tận dụng read replica là lãng phí.
- **Spring `@Primary`/`@Qualifier` chọn datasource**: chỉ work lúc wire bean (compile-time), không routing được runtime theo tenant.
