# STEP-10: Documentation — ARCHITECTURE.md + CODING_RULES + README + CONTRIBUTING

## Mục tiêu

Hoàn thiện bộ tài liệu kèm template:
- `docs/ARCHITECTURE.md` — trỏ tới ADR, giải thích Clean Architecture có chọn lọc
- `docs/CODING_RULES.md` — 14 mục đầy đủ, gồm Javadoc rule (mục 3) trực tiếp trong file
- `docs/rules/` — 3 file rules chuyên biệt với ví dụ từ module `Product`
- `README.md` — clone → config → run, hướng dẫn thêm module mới
- `CONTRIBUTING.md` + Definition of Done checklist
- Script/hướng dẫn "tạo module mới" (nhân bản skeleton từ `Product`)

---

## ADR ràng buộc

| ADR | Quyết định liên quan |
|-----|---------------------|
| ADR-0001–0013 | `ARCHITECTURE.md` PHẢI nhất quán tuyệt đối với tất cả ADR; không mâu thuẫn |
| ADR-0009 | Không đề cập Docker trong README deploy section |
| ADR-0010 | README test section: shared instances, không Testcontainers |
| ADR-0011 | `CODING_RULES.md` mô tả đầy đủ R1–R17 + Checkstyle/PMD/SpotBugs |

---

## Prerequisite

- STEP-01 đến STEP-09 hoàn thành (tài liệu mô tả code đã implement)

---

## Files cần tạo

```
docs/
├── ARCHITECTURE.md
├── CODING_RULES.md
└── rules/
    ├── performance.md
    ├── database-performance.md
    └── fault-tolerance.md

README.md
CONTRIBUTING.md
scripts/
└── new-module.sh                       ← skeleton generator (bash)
```

---

## Chi tiết thực hiện

### docs/ARCHITECTURE.md

Cấu trúc:
1. **Tổng quan** — Clean Architecture có chọn lọc — 4 layer (presentation/application/domain/infrastructure), không Use Case interface
2. **Package structure** — tree `presentation/ application/ domain/ infrastructure/ common/ config/` với giải thích từng layer và Dependency Rule
3. **8 class taxonomy** — bảng từ §3.1b (Request DTO, Response DTO, gRPC proto, MQ Event, Command, Result, JPA Entity, ES Document)
4. **Multi-datasource routing** — diagram 4-pool + LazyProxy; Phase 1 vs Phase 2
5. **Dynamic input** — diagram 3 kênh → Command → Service
6. **ADR index** — bảng 13 ADR (0001–0013), link đến từng file; **PHẢI nhất quán với `docs/ADR/README.md`**
7. **Hướng dẫn mở rộng** — thêm module mới, thêm kênh input, đổi DB persistence

**Ràng buộc quan trọng:**
- ARCHITECTURE.md KHÔNG được tự diễn giải khác ADR — chỉ trỏ tới và tóm tắt
- Nếu có điểm mâu thuẫn → ADR thắng (ghi rõ trong ARCHITECTURE.md)
- Không đề cập Docker, Testcontainers, SEQUENCE PK (trái ADR-0009, ADR-0010, ADR-0007)

### docs/CODING_RULES.md

14 mục theo §4b của prompt:

| Mục | Nội dung | Enforce |
|-----|----------|---------|
| 1 | Naming convention (bảng package/class/method/constant/boolean) | Checkstyle |
| 2 | Functions (làm 1 việc, ≤30 dòng, abstraction level, ≤3 params, CQS, DRY) | PMD |
| 3 | **Comment Class & Function** (Javadoc MUST, @param/@return/@throws, WHY không WHAT) | Checkstyle |
| 4 | Formatting (120 chars, 4 spaces, import order, class ≤300 dòng) | Spotless + Checkstyle |
| 5 | Error handling (BaseException → Business/System, throw early catch late, no null return) | ArchUnit R14, PMD |
| 6 | Logging (SLF4J, placeholder {}, không log sensitive, traceId MDC) | ArchUnit R15, R16 |
| 7 | Class design & SOLID (SRP, private fields, cohesion) | Code review |
| 8 | Objects vs Data Structures (Entity vs DTO/Command/Response, record cho Java 21) | ArchUnit R13 |
| 9 | Java 21 features (record, sealed, pattern matching, text block, virtual threads) | — |
| 10 | Quy tắc kiến trúc R1–R17 — Dependency Rule `presentation → application → domain ← infrastructure` (+ "vi phạm fail tại ArchUnit test nào") | ArchUnit |
| 11 | Performance & Concurrency (→ `docs/rules/performance.md`) | Code review |
| 12 | Database performance (→ `docs/rules/database-performance.md`) | Code review + test |
| 13 | Fault Tolerance (→ `docs/rules/fault-tolerance.md`) | Code review + test |
| 14 | Boy Scout Rule + Checklist PR review | Code review |

**Mục 3 phải nằm trực tiếp trong `CODING_RULES.md`** (không tách file — §4b yêu cầu).

### docs/rules/performance.md

9 mục từ §4b với ví dụ từ module `Product`:
1. Thread pool & Executor — `AsyncConfig` bean trong template
2. @Async + @Transactional safety — ví dụ `ProductService`
3. Concurrency safety — `@Service` fields phải `final` (R12)
4. ThreadLocal / TenantContext safety — `TenantContext.clear()` trong interceptor
5. Parallel processing — `CompletableFuture` fan-out trong outbound client
6. Caching (Redis) — key có tenant, TTL, evict sau commit
7. API layer — pagination `searchProduct`, HTTP client pool
8. Serialization — ObjectMapper config trong `RedisConfig`
9. Memory & GC — JVM flags trong `deploy/start.sh`

### docs/rules/database-performance.md

5 mục từ §4b với ví dụ từ bảng `product`:
1. Indexing — FK indexes, `(com_id, active, code)` composite, Liquibase
2. N+1 query — `@EntityGraph` cho `ProductJpaEntity` relations, test đếm SQL
3. Batch insert — `JdbcTemplate.batchUpdate` cho bulk import `product`
4. Connection pool (HikariCP) — 4 pool sizing, `LazyConnectionDataSourceProxy`
5. Transaction — ngắn nhất có thể, `readOnly=true`, pagination, keyset

### docs/rules/fault-tolerance.md

8 mục từ §4b (đã viết chi tiết trong prompt §4b) với ví dụ từ `ExternalPricingClient`:
1. Phạm vi áp dụng — chỉ outbound HTTP
2. 3 lớp BẮT BUỘC — `TimeLimiter → CircuitBreaker → Retry`
3. Vị trí annotation — adapter, không Service
4. Fallback rõ ràng — throw `BusinessException` cho write
5. Instance riêng — không dùng 1 config chung
6. Retry — không retry 4xx
7. Gotcha — self-invocation, AOP silent fail, CompletableFuture
8. Observability — Micrometer metrics, alert khi OPEN

### README.md

Sections:
1. **Quick start**: clone → `mvn verify` → `java -jar`
2. **Prerequisites**: JRE 21, MSSQL/PG/ES/Kafka/Redis cài sẵn
3. **Config**: copy `deploy/application-prod.yml.example`, set env vars
4. **Đổi tên service**: 5 bước (rename package, artifact id, application name)
5. **Thêm module mới**: copy `Product` skeleton, rename, wire interface
6. **Thêm kênh input**: thêm class trong `presentation/` chỉ — không đụng `application/`
7. **Đổi DB persistence**: `@Transactional` routing tự động; Phase 2 migration path
8. **Bật/tắt kênh**: `app.inbound.grpc.enabled`, `app.inbound.messaging.enabled`
9. **CI**: GitHub Actions workflow, secrets cần set, artifact

### CONTRIBUTING.md

- **Definition of Done** (copy từ §2): 10 tiêu chí checklist
- **PR template**: title, description, test plan, DoD checklist
- **Commit convention**: `feat/fix/refactor/docs/test/chore`
- **Code review checklist**: ưu tiên R1–R16, comment WHY, naming, SOLID

### scripts/new-module.sh

```bash
#!/bin/bash
# Nhân bản skeleton Product → NewModule
# Usage: ./scripts/new-module.sh Order order

MODULE_NAME=$1   # e.g. "Order"
MODULE_LOWER=$2  # e.g. "order"

# Copy: application/catalog/command/Create*Command.java → application/${MODULE_LOWER}/command/Create${MODULE_NAME}Command.java
# Copy: application/catalog/result/*Result.java → application/${MODULE_LOWER}/result/*Result.java
# Copy: domain/catalog/repository/*Repository.java → domain/${MODULE_LOWER}/repository/${MODULE_NAME}Repository.java
# Copy: domain/catalog/model/*.java → domain/${MODULE_LOWER}/model/*.java
# etc.
# sed replace: Product → $MODULE_NAME, product → $MODULE_LOWER, catalog → $MODULE_LOWER
```

---

## Coding Rules Checklist

| Kiểm tra | Chi tiết |
|----------|---------|
| ARCHITECTURE.md không mâu thuẫn ADR | Không đề cập Docker, Testcontainers, SEQUENCE PK |
| CODING_RULES.md đủ 14 mục | Mục 3 (Javadoc) nằm trong file, không tách |
| docs/rules/ đủ 3 file | performance.md, database-performance.md, fault-tolerance.md |
| Ví dụ từ module Product | Mọi rule có ví dụ code từ `ProductService`, `ProductController`, v.v. |
| README không hardcode infra | Chỉ env var placeholder |

---

## Acceptance Criteria (Verify)

1. `docs/ARCHITECTURE.md` tồn tại, trỏ tới đủ 13 ADR (0001–0013), không mâu thuẫn bất kỳ ADR nào.
2. `docs/CODING_RULES.md` có đủ 14 mục; mục 3 có nội dung Javadoc rule trực tiếp; mục 10 mô tả R1–R17 đầy đủ.
3. `docs/rules/performance.md`, `database-performance.md`, `fault-tolerance.md` tồn tại với ≥ 5 mục mỗi file.
4. `README.md` có section "Thêm module mới" với ít nhất 5 bước cụ thể.
5. `CONTRIBUTING.md` có Definition of Done checklist ≥ 8 tiêu chí.
6. `scripts/new-module.sh` tồn tại và executable; chạy với args `Order order` tạo skeleton files.
7. Không còn reference Docker/Testcontainers trong bất kỳ file docs nào (grep kiểm tra).
8. Không còn reference đến package cũ (`api/`, `service/`, `repository/`, `persistence/`) trong bất kỳ file docs nào (grep kiểm tra).
