# PROMPT: Xây dựng Java Boilerplate dùng chung cho team

> **Cách dùng:** Copy toàn bộ nội dung file này đưa cho AI agent (Claude Code / Cursor / v.v.)
> để generate boilerplate. File `docs/DB_TABLE.md` phải nằm cùng repo để AI đọc schema mẫu.
> Mọi quyết định kiến trúc bên dưới là **bắt buộc (MUST)** trừ khi ghi rõ là tùy chọn (MAY/SHOULD).
>
> ⚠️ **ĐỌC TRƯỚC TIÊN:** `docs/ADR/` (0001–0012) là **source of truth** cho mọi quyết định kiến trúc.
> Khi prompt và ADR khác nhau, **ADR thắng**. Prompt này chỉ diễn giải/triển khai các ADR đó.

---

## 0. Vai trò & Mục tiêu

Bạn là **Senior Java Platform Engineer**. Nhiệm vụ: xây dựng một **Java boilerplate (starter template)**
làm nền tảng chuẩn cho **toàn bộ team** phát triển các microservice mới. Template này phải:

1. **Production-ready** ngay khi clone: build được, chạy được, có test, có CI, có observability.
2. **Kiến trúc Layered thực dụng (KHÔNG phải DDD/Hexagonal thuần):**
   - Giữ tầng **Service** truyền thống — business logic nằm ở Service là **chấp nhận được**, KHÔNG bắt buộc
     dồn logic vào rich domain model, KHÔNG bắt buộc ports & adapters ở mọi nơi.
   - Model có thể là POJO/entity "mỏng" (gần getter/setter) — không cấm anemic model.
   - **Tính "linh hoạt/dynamic" CHỈ áp dụng cho đúng 2 ranh giới: Input và Persistence.** Phần ở giữa
     (Controller → Service → Repository) là layered cổ điển, đơn giản, dễ đọc.
3. **Dynamic Input**: cùng một Service phải gọi được từ **REST, gRPC, và Message Queue** — thêm/bớt một
   kênh input chỉ là thêm/bớt một lớp mỏng gọi vào Service, không sửa business logic.
4. **Dynamic Persistence (2 trục):**
   - **Write/read-by-id** trên RDBMS qua **multi-datasource**: cùng lúc kết nối **MSSQL (KH cũ)** và
     **PostgreSQL (KH mới)**, định tuyến theo tenant/khách hàng — dùng chung hoặc tách DB linh hoạt.
   - **Search** đọc từ **Elasticsearch (read-only)**; việc đồng bộ SQL→ES do **CDC pipeline ngoài** lo,
     template KHÔNG ghi ES.
   - Service chỉ thấy **interface** (`ProductRepository` cho write, `ProductSearchRepository` cho search),
     không biết DB nào — swap/routing qua config.
5. Là **mẫu sống**: có sẵn 1 module demo hoàn chỉnh (`Product`) để team copy & nhân bản, dùng làm mẫu microservice.

---

## 1. Tech Stack (BẮT BUỘC)

| Thành phần        | Phiên bản / Lựa chọn                                            |
|-------------------|-----------------------------------------------------------------|
| Language          | **Java 21** (dùng record, sealed, pattern matching, virtual threads) |
| Framework         | **Spring Boot 3.x** (Spring 6.x), Jakarta EE namespace          |
| Build             | **Maven** (multi-module hoặc single-module + package separation — xem §3) |
| Relational DB     | **MSSQL Server** + **PostgreSQL** (cùng tồn tại, chọn qua profile/config) |
| Search/NoSQL      | **Elasticsearch 9.x** (dùng official `co.elastic.clients:elasticsearch-java`, KHÔNG dùng Spring Data Elasticsearch deprecated client) |
| ORM/Data          | Spring Data JPA (relational) + Elasticsearch Java Client (search) |
| Migration         | **Liquibase** (hỗ trợ đa DB tốt hơn Flyway cho MSSQL+PG) — changelog tách theo DB nếu cần |
| Inbound           | REST (Spring Web MVC / WebFlux — chọn MVC + virtual threads), **gRPC** (`grpc-spring-boot-starter`), **Message Queue** (Kafka **hoặc** RabbitMQ — abstract qua port) |
| Mapping           | **MapStruct** (compile-time, không reflection) |
| Validation        | Jakarta Bean Validation (Hibernate Validator) |
| Cache             | **Redis** (distributed, qua Spring Data Redis / Lettuce) — cache logic xử lý; **Caffeine** (local, optional L1) |
| API Doc           | **springdoc-openapi** (Swagger UI) cho REST; `.proto` cho gRPC |
| Observability     | Micrometer + Spring Boot Actuator + structured JSON logging. **Mặc định (implement sẵn):** logging qua **`net.logstash.logback:logstash-logback-encoder`** (JSON + appender → Logstash); trace/APM qua **`co.elastic.apm:apm-agent-attach`** (self-attach Elastic APM agent lúc bootstrap). **Pluggable** — các backend khác (OpenTelemetry → otel-collector, ...) thiết kế interface/profile để **phát triển sau**, chưa implement ở bản đầu. |
| Test              | JUnit 5, AssertJ, Mockito, **ArchUnit**. Integration test chạy với **shared test instances** (MSSQL/PG/ES/Kafka/Redis cài sẵn trên server test) qua profile `test` + config ngoài — **KHÔNG Testcontainers/Docker**. Bắt buộc có chiến lược **cách ly dữ liệu** (xem §2.6). |
| Đóng gói & Deploy | **On-premise, KHÔNG dùng Docker.** Đóng gói **executable fat JAR** (Spring Boot); chạy bằng JRE 21 cài trên server. Kèm **script khởi động** (`start.sh`/`.bat`) + mẫu **systemd unit** (Linux) hoặc Windows Service; config tách ngoài (`application-{env}.yml` + env var), không nhúng vào artifact. |
| Fault Tolerance   | **Resilience4j** (`resilience4j-spring-boot3`) — Circuit Breaker + Retry + TimeLimiter + Bulkhead cho outbound REST; `spring-boot-starter-aop` bắt buộc đi kèm |
| Code Quality      | Spotless/google-java-format, Checkstyle, SpotBugs, JaCoCo (coverage gate) |

> Nếu phải chọn 1 MQ để implement mẫu: dùng **Kafka**. Nhưng port `EventPublisherPort` /
> `MessageConsumer` phải tổng quát để team thay RabbitMQ dễ dàng.

---

## 2. Tiêu chí chất lượng BẮT BUỘC (Definition of Done cho mọi dự án sinh từ template)

AI phải hiện thực hóa và **enforce tự động** (test/lint/CI) các tiêu chí sau, không chỉ ghi trong docs:

### 2.1 Clean Code
- Đặt tên theo **ubiquitous language** của domain, không dùng tên kỹ thuật (`processData`, `handleItem` → cấm).
- Method ngắn, một nhiệm vụ; tránh nesting sâu (early return).
- Không magic number/string → constant hoặc enum.
- Comment giải thích **tại sao**, không phải **cái gì**.
- Enforce: **Checkstyle + Spotless** chạy trong CI, fail build nếu vi phạm format.

### 2.2 SOLID (áp dụng thực dụng, KHÔNG giáo điều)
- **S**: Controller/gRPC/Consumer chỉ lo I/O (parse, validate, map); Service lo business logic; Repository lo data.
- **O**: thêm kênh input mới hoặc loại DB mới = thêm lớp mới, **không sửa** Service.
- **L**: các implementation của `Repository` thay thế được nhau qua cùng interface (JPA ↔ ES).
- **I**: interface gọn, theo nhu cầu sử dụng; tránh "fat interface" gom tất cả.
- **D**: Service phụ thuộc `Repository` **interface**, không phụ thuộc class cụ thể. Inject interface, constructor injection.

### 2.3 Quy tắc phụ thuộc — enforce bằng ArchUnit (BẮT BUỘC, mọi rule phải có test verify)
Mục tiêu KHÔNG phải cô lập "domain thuần", mà là **giữ các ranh giới có thể thay thế/scale được**.
Mỗi rule dưới đây phải có **một ArchUnit test cụ thể** chạy trong CI, fail build nếu vi phạm:

**Ranh giới Input → Service → Persistence:**
- R1. Tầng **input** (`api.web`, `api.grpc`, `api.messaging`) **CẤM** truy cập `repository` hoặc `persistence`
  trực tiếp — phải đi qua `service`.
- R2. Tầng **service** **CẤM** import implementation persistence (`persistence..`) — chỉ được phụ thuộc
  **interface** trong `repository`.
- R3. `persistence` **CẤM** phụ thuộc `api` (chỉ đi 1 chiều).

**Tách repository write/search (SOLID — ISP):**
- R4. Interface trong `repository` phải kết thúc bằng `Repository`; chỉ định nghĩa ở package `repository`.
- R5. Class hiện thực `ProductRepository` (ghi/đọc-theo-ID) **chỉ** được nằm trong `persistence.relational`.
- R6. Class hiện thực `ProductSearchRepository` (search) **chỉ** được nằm trong `persistence.search`.
- R7. `persistence.search` (Elasticsearch) là **read-only** — CẤM expose method ghi/xóa (CDC ngoài lo việc index).

**Quy ước chung:**
- R8. Controller kết thúc `Controller`, gRPC service kết thúc `GrpcService`, consumer kết thúc `Consumer`;
  mỗi class input chỉ phụ thuộc đúng các interface trong `service`.
- R9. `@Transactional` chỉ xuất hiện ở tầng `service` (không ở `api`/`persistence`).

**Coding rules — enforce bằng ArchUnit (R10–R16, ADR-0011):**
- R10. CẤM `@Autowired` trên **field** toàn codebase — bắt buộc constructor injection.
- R11. Field kiểu `org.slf4j.Logger` phải `private static final` trong mọi class.
- R12. Field trong class annotated `@Service` phải là `final` — stateless singleton, thread-safe khi gọi đồng thời từ REST/gRPC/MQ.
- R13. Class trong package `command` hoặc `result`, hoặc tên kết thúc `Command`/`Query`/`Result`/`Request`/`Response`/`Event` phải là `record` (Java 21).
- R14. Class tên kết thúc `Exception` phải kế thừa `BaseException`.
- R15. Cấm truy cập `System.out`, `System.err`, `Throwable.printStackTrace()` — dùng SLF4J.
  *(Dùng `GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS`)*
- R16. Cấm dùng `java.util.logging`; cấm throw `Exception`/`RuntimeException` chung — dùng `BusinessException`/`SystemException`.
  *(Dùng `GeneralCodingRules.NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING` + `NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS`)*

> Idempotency và logic nghiệp vụ KHÔNG enforce được bằng ArchUnit → bắt buộc qua code review + test (xem §2.5).
> Comment chất lượng (WHY vs WHAT), tên tiết lộ ý định, ubiquitous language → chỉ kiểm qua **code review** (không có tool).

### 2.3b Checkstyle / PMD / SpotBugs — enforce coding convention (BẮT BUỘC, ADR-0011)

Ba công cụ bổ sung cho ArchUnit, mỗi cái một vai trò riêng. Tất cả chạy trong CI, **fail build** khi vi phạm HIGH severity.

**Checkstyle** (`checkstyle.xml`, chạy qua `maven-checkstyle-plugin`):

| Rule | Cấu hình | Enforce |
|---|---|---|
| `MissingJavadocType` | scope=public | Javadoc bắt buộc cho mọi class/interface public |
| `MissingJavadocMethod` | scope=public | Javadoc bắt buộc cho mọi method public |
| `JavadocMethod` | validateThrows=true | `@param`/`@return`/`@throws` phải khớp chữ ký |
| `MethodLength` | max=30, countEmpty=false | Method ≤ 30 dòng logic |
| `LineLength` | max=120 | Dòng ≤ 120 ký tự |
| `AvoidStarImport` | — | Cấm wildcard import |
| `ImportOrder` | groups=java,javax,org,com | Thứ tự java→javax→third-party→project |
| `MagicNumber` | ignoreNumbers=-1,0,1,2 | Cấm magic number — dùng constant/enum |
| `ConstantName` | SCREAMING_SNAKE | Hằng số đúng convention |
| `TypeName`, `MethodName`, `LocalVariableName` | PascalCase / camelCase | Naming convention |
| `RegexpSingleline` | `\s+$` | Cấm trailing whitespace |

Spotless (google-java-format) bổ sung indent, dấu ngoặc, line ending — `mvn spotless:apply` fix tự động.

**PMD** (`pmd.xml`, chạy qua `maven-pmd-plugin`; HIGH → fail, MEDIUM → warn):

| Rule | Ngưỡng | Lý do |
|---|---|---|
| `CyclomaticComplexity` | method ≤ 10, class ≤ 50 | Method phức tạp khó test/maintain |
| `TooManyFields` | max=15 | Class quá nhiều field thường vi phạm SRP |
| `TooManyMethods` | max=25 | Tín hiệu cần tách class |
| CPD (copy-paste) | minimumTokens=100 | DRY — đoạn code lặp ≥ ~5 dòng |
| `AvoidCatchingGenericException` | — | Cấm `catch (Exception e)` chung |
| `NullAssignment` | — | Cấm gán null — dùng `Optional` |
| `CloseResource` | — | Stream/connection phải close |
| `UnusedImports`, `UnusedLocalVariable` | — | Giữ code sạch |
| `JUnitTestsShouldIncludeAssert` | — | Test phải có assert |
| Ruleset security | `category/java/security.xml` | SQL injection pattern, hardcoded credential, weak random |

Exclude generated code (MapStruct) khỏi CPD bằng `pmd-exclusions.properties`.

**SpotBugs** (`spotbugs-maven-plugin` + `find-sec-bugs` plugin; HIGH → fail, MEDIUM → warn):

| Category | Detector | Lý do |
|---|---|---|
| Null | `NP_*` | Null pointer dereference chưa handle |
| Resource | `OBL_UNSATISFIED_OBLIGATION` | Stream/connection leak |
| Concurrency | `IS2_INCONSISTENT_SYNC`, `STCAL_*` | Race condition, non-static SimpleDateFormat |
| Security | `SQL_*` (find-sec-bugs) | SQL injection qua string concat |
| Security | `PREDICTABLE_RANDOM` | `Math.random()` trong context bảo mật |
| Security | `XSS_*` (find-sec-bugs) | XSS risk trong response |
| Bad practice | `ES_COMPARING_STRINGS_WITH_EQ` | `==` so sánh String |

`find-sec-bugs` plugin bổ sung OWASP Top 10 detector cho toàn bộ codebase.

> SpotBugs chạy chậm (~30s/module) — trong CI có thể tách thành job riêng song song với unit test.
> PMD CPD có thể false positive với generated code của MapStruct — exclude file `*Mapper_*.java`.

**Ánh xạ tổng quát — mỗi công cụ enforce đúng việc của nó:**

| Loại rule | Công cụ |
|---|---|
| Ranh giới package, dependency hướng | ArchUnit R1–R9 |
| Coding convention structural (annotation, modifier, hierarchy) | ArchUnit R10–R16 |
| Javadoc presence, method length, naming format, magic number | Checkstyle |
| Complexity, copy-paste, generic exception, null assignment | PMD |
| Bug pattern, null dereference, resource leak, security | SpotBugs |
| Comment chất lượng (WHY), tên ngữ nghĩa, ubiquitous language | **Code review** |

### 2.4 Model & Service (thực dụng)
- Model là POJO đơn giản (entity/DTO) — **được phép** anemic; logic nằm ở Service là chấp nhận được.
- Khuyến khích (SHOULD, không bắt buộc) tách logic phức tạp thành class riêng để Service không phình to.
- Service là nơi đặt `@Transactional`; không rải transaction ở Controller hay Repository.

### 2.5 Error Handling & API Contract
- Exception phân tầng: `BusinessException` (domain) → map sang HTTP/gRPC status ở adapter.
- REST trả lỗi theo **RFC 7807 Problem Details** (`application/problem+json`).
- Có `@RestControllerAdvice` global; gRPC có interceptor map exception; consumer MQ có DLQ + retry policy.
- Response format thống nhất (envelope hoặc Problem Details) — định nghĩa rõ và áp dụng nhất quán.

### 2.5b Idempotency (BẮT BUỘC cho input bất đồng bộ)
- MQ là **at-least-once** → consumer PHẢI idempotent. Hiện thực mẫu: bảng `processed_message`
  (message id / idempotency key + trạng thái), check-then-process trong cùng transaction; trùng thì bỏ qua.
- REST cho thao tác tạo/ghi: hỗ trợ header `Idempotency-Key` (SHOULD) để client retry an toàn.
- Có **DLQ** + retry/backoff policy cho consumer; message lỗi không chặn luồng.
- Cung cấp abstraction tái dùng (vd `IdempotencyStore` / annotation `@Idempotent`) để mọi consumer dùng chung.

### 2.6 Testing
- Unit test cho service/logic (thuần, mock repository — không cần hạ tầng).
- **Integration test với shared test instances (KHÔNG Docker/Testcontainers):** kết nối tới MSSQL/PG/ES/Kafka/Redis
  cài sẵn trên server test qua profile `test` + config ngoài (`application-test.yml`/env). Bỏ qua (skip) khi
  không cấu hình được endpoint, để `mvn verify` vẫn chạy ở máy chưa có hạ tầng.
- **Cách ly dữ liệu BẮT BUỘC** (vì instance dùng chung — tránh test giẫm chân nhau):
  - Relational: bọc `@Transactional` rollback sau mỗi test, hoặc schema/prefix riêng theo test-run.
  - Elasticsearch: index riêng theo test-run (vd `product-test-{runId}`), xóa sau khi xong.
  - Kafka: topic + consumer group riêng theo test-run.
  - Redis: dùng database index riêng cho test, flush sau khi xong.
- Test routing multi-datasource, idempotency consumer, cache (key theo tenant), và **đếm SQL chặn N+1**.
- ArchUnit test cho toàn bộ R1–R9.
- **JaCoCo coverage gate**: service + logic ≥ 80% (config trong pom, fail build nếu thấp hơn).

### 2.7 Security (baseline)
- Spring Security cấu hình sẵn (resource server JWT/OAuth2 — có thể disable qua profile cho local).
- Không hardcode secret → dùng env var / Spring Config / Vault placeholder.
- Validate mọi input ở biên (adapter), không tin dữ liệu ngoài.
- Audit fields (`creator/updater/create_time/update_time`) tự động điền qua `AuditorAware` / JPA Auditing.

### 2.8 Observability & Vận hành (mặc định Logstash + Elastic APM; pluggable cho tương lai)
- Structured logging JSON, có **traceId/spanId/correlationId** xuyên suốt REST→service→MQ→DB (qua MDC,
  propagate qua HTTP header + message header). Code ứng dụng dùng SLF4J **trung lập**, không khóa vào backend nào.

**Mặc định — IMPLEMENT SẴN ở bản đầu:**
- **LOG → Logstash**: dependency `net.logstash.logback:logstash-logback-encoder`; cấu hình `logback-spring.xml`
  với `LoggingEventCompositeJsonEncoder`/`LogstashEncoder` + `LogstashTcpSocketAppender` (đích Logstash qua env,
  có fallback console-json cho local). Field bắt buộc: `traceId`, `spanId`, `service`, `tenant`, `level`, `timestamp`.
- **TRACE/APM → Elastic APM**: dependency `co.elastic.apm:apm-agent-attach`; gọi `ElasticApmAttacher.attach()`
  ngay khi bootstrap (self-attach — **KHÔNG cần `-javaagent` ngoài lệnh chạy**). Cấu hình qua
  `elasticapm.properties`/env (`service_name`, `server_url`, `application_packages`, `environment`).
  traceId trong log map đúng với APM transaction (Elastic APM tự bơm trace id vào MDC).
- On-premise: app **kết nối tới Logstash + APM Server + Kibana + Elasticsearch đã cài sẵn trên server**;
  endpoint cấu hình qua env/`application-{env}.yml` (`logstash.host`, `elastic.apm.server_url`, ...), không nhúng cứng.

**Pluggable — PHÁT TRIỂN SAU (chỉ chừa interface/cấu trúc, chưa implement):**
- Trừu tượng hóa để sau thêm **OpenTelemetry → otel-collector** (hoặc backend khác) mà không sửa code nghiệp vụ:
  log dùng SLF4J trung lập, trace context theo chuẩn **W3C `traceparent`** để tương thích về sau.
- Chọn backend qua `obs.log=*` / `obs.tracing=*`; bản đầu chỉ hiện thực `logstash` + `elastic-apm`,
  các giá trị khác (`otel`, ...) để TODO + ADR ghi lộ trình.

**Quy tắc ràng buộc (giữ cho tương lai khỏi vỡ):**
- Hai trục độc lập: **LOG** (logback appender, không phải agent) vs **TRACE/APM**.
- Khi sau này thêm OTel agent: **KHÔNG** chạy đồng thời Elastic APM + OTel agent (xung đột instrumentation) — chọn 1.
- Log JSON luôn bật ở mọi cấu hình; đổi appender đích KHÔNG được đổi format/field `traceId`.

> Bản đầu = tổ hợp **Logstash (log) + Elastic APM (trace)** — toàn bộ Elastic stack. Mở rộng OTel làm sau.
- Actuator: `/health` (liveness, readiness), `/metrics`, `/prometheus`.
- Auto-instrument REST, gRPC, JPA (multi-datasource), Kafka, Redis.
- Graceful shutdown, connection pool (HikariCP per datasource) tuning mẫu.

### 2.9 12-Factor & Config
- Config qua env/profile (`application-{local,dev,prod}.yml`), không commit secret.
- Multi-DB chọn qua profile/property (vd `app.datasource.type=mssql|postgresql`).
- Stateless service, sẵn sàng scale ngang.

### 2.10 Performance & Concurrency (baseline BẮT BUỘC trong template)
Triết lý: **đo trước khi tối ưu**. Nhưng các baseline sau phải có sẵn (không phải tối ưu sớm, mà là default an toàn):
- Executor cấu hình sẵn: tách pool I/O vs CPU, queue hữu hạn, rejection policy; `@Async` luôn chỉ định executor.
  Java 21 → bật **Virtual Threads** cho request xử lý I/O.
- **Không mutable shared state** trong `@Service`/singleton (thread-safe by design — quan trọng vì Service được
  gọi đồng thời từ REST/gRPC/MQ).
- **Tenant context an toàn**: ThreadLocal routing phải clear sau mỗi request (tránh leak tenant qua thread pool).
- List/search API có **pagination** bắt buộc; HTTP client có connection pool + timeout; ObjectMapper tối ưu sẵn.
- **Redis cache** cho logic xử lý: có TTL, key gồm tenant id, evict sau commit; container chạy với
  `MaxRAMPercentage`; JFR/GC log bật được ở prod.
- Có ví dụ mẫu trong module `Product` (vd fan-out `CompletableFuture` khi đọc nhiều nguồn, batch xử lý).

> Chi tiết rule + anti-pattern + checklist nằm ở `docs/rules/performance.md` (§4b). Phần lớn rule này
> kiểm qua **code review**; chỉ một số ít enforce tự động (vd cấm field mutable có thể thêm rule tĩnh nếu khả thi).

### 2.11 Database Performance (baseline BẮT BUỘC trong template)
- **HikariCP pool riêng cho từng datasource** (MSSQL, PG), sizing + timeout + `leakDetectionThreshold` cấu hình sẵn.
- Association mặc định `LAZY`; ví dụ đọc quan hệ của `Product` dùng **fetch join/`@EntityGraph`** — không N+1.
  Có **test đếm số SQL** (datasource-proxy/Hibernate statistics) chặn regression N+1.
- Index cho FK + cột lọc phổ biến khai báo trong **Liquibase** (per-DB).
- PK giữ `int identity` (auto-increment). Vì `IDENTITY` không gom được batch insert ở Hibernate → **bulk insert
  bắt buộc dùng `JdbcTemplate.batchUpdate`/native**, không lặp `save()`. `batch_size`/`order_*` cấu hình cho update/delete.
- List/search API **pagination** (ưu tiên keyset khi offset lớn); read-only query gắn `@Transactional(readOnly=true)`.
- KHÔNG gọi external (API/MQ) trong transaction DB; 1 request chỉ chạm 1 RDBMS (tránh distributed transaction).

> Chi tiết + checklist ở `docs/rules/database-performance.md` (§4b). Phần lớn kiểm qua review + test đếm SQL.

---

## 3. Kiến trúc dự án (BẮT BUỘC) — Layered thực dụng, linh hoạt ở Input & Persistence

**Mô hình chủ đạo: Layered cổ điển** `Input → Service → Repository`. Đơn giản, dễ đọc, dễ onboard.
Chỉ **2 ranh giới được trừu tượng hóa để swap được**: lớp **Input** và lớp **Persistence**.
Phần lõi (Service + model) viết bình thường, KHÔNG ép DDD/Hexagonal.

```
            ┌─────────── INPUT (linh hoạt: thêm/bớt kênh) ───────────┐
  REST ─────┤ web (Controller)                                       │
  gRPC ─────┤ grpc (GrpcService)        ──→  SERVICE  ──→  REPOSITORY (interface)
  MQ ───────┤ messaging (Consumer)         (business        │  linh hoạt: swap impl
            └────────────────────────────   logic +        ┌┴──────────────┐
                                            @Transactional) │ mssql / pg / es │
                                                            └─────────────────┘
```

### 3.1 Cấu trúc — Single module, tách bằng package

```
java-boilerplate/
├── pom.xml
├── deploy/                            # On-premise (KHÔNG Docker)
│   ├── start.sh / start.bat           # script chạy fat JAR với JVM flags
│   ├── app.service                    # mẫu systemd unit (Linux)
│   └── application-prod.yml.example   # mẫu config ngoài (trỏ tới hạ tầng on-prem)
├── docs/
│   ├── DB_TABLE.md                    # schema nguồn (đã có)
│   ├── ARCHITECTURE.md                # giải thích kiến trúc + hướng dẫn
│   └── ADR/                           # Architecture Decision Records
└── src/main/java/com/company/<service>/
    ├── api/                           # INPUT — lớp mỏng, chỉ map I/O rồi gọi Service
    │   ├── web/                        # REST Controller
    │   │   └── dto/                     # ProductCreateRequest, ProductResponse (record)
    │   ├── grpc/                       # gRPC service impl + .proto (proto-generated classes)
    │   └── messaging/                  # Kafka/RabbitMQ consumer (+ publisher)
    │       └── dto/                     # ProductCreatedEvent, ... (record) — schema MQ
    ├── service/                        # BUSINESS LOGIC — ProductService, @Transactional ở đây
    │   ├── ProductService.java         # logic chính; nhận Command, trả Result
    │   ├── command/                     # CreateProductCommand, UpdateProductPriceCommand (record) — input Service
    │   └── result/                      # ProductResult, ProductSearchResult (record) — output Service
    ├── repository/                     # ABSTRACTION persistence — interface (Service chỉ thấy package này)
    │   ├── ProductRepository.java       # write + read-by-id (RDBMS)
    │   └── ProductSearchRepository.java # search (Elasticsearch, READ-ONLY)
    ├── persistence/                    # IMPLEMENTATION — Service KHÔNG import package này; entity KHÔNG ra ngoài
    │   ├── relational/                 # Giai đoạn 1: 1 bộ entity chung; Giai đoạn 2: tách mssql/ + postgresql/
    │   │   ├── entity/                  # (Giai đoạn 1) ProductJpaEntity — dùng chung MSSQL + PG
    │   │   │   # (Giai đoạn 2) entity/ bị thay bởi mssql/entity/ + postgresql/entity/
    │   │   ├── ProductRelationalRepository.java  # implements ProductRepository
    │   │   │   # Giai đoạn 1: Spring Data JPA + AbstractRoutingDataSource
    │   │   │   # Giai đoạn 2: delegator → gọi MssqlJpaRepo hoặc PgJpaRepo theo TenantContext
    │   │   │   # Trong cả 2 giai đoạn: map entity → Result NỘI BỘ; trả Result ra ngoài
    │   │   └── routing/                 # TenantRoutingDataSource (giai đoạn 1) + TenantContext (cả 2 giai đoạn)
    │   └── search/                     # ES document + ProductEsRepository implements ProductSearchRepository
    │       └── document/                # ProductDocument — ES read-only
    ├── common/                         # exception, error response, audit, idempotency, cache, tenant context, mapper (MapStruct), util
    └── config/                         # @SpringBootApplication, security, observability (pluggable), datasource routing, redis/cache wiring
```

> **Không có package `model/` hay class "domain model" trung gian.** Xem §3.1b để rõ taxonomy class.
> Không có `domain/` thuần hay `port/in`, `port/out`. Giữ tên trực quan để team quen Layered đọc hiểu ngay.

### 3.1b Taxonomy class — không có domain model, chỉ có input/output

Mọi class trong dự án thuộc đúng **một** trong 8 loại dưới đây. Không có class "trung gian" hay "domain model" riêng biệt. JPA Entity là chi tiết nội bộ của `persistence/` — **Service không bao giờ thấy entity**.

| Loại | Package | Đặc điểm | Ví dụ |
|---|---|---|---|
| **Request DTO** | `api/web/dto/` | Input REST. `record`. KHÔNG dùng lại cho kênh khác. | `ProductCreateRequest` |
| **Response DTO** | `api/web/dto/` | Output REST. `record`. Map từ `Result`. | `ProductResponse` |
| **gRPC (proto)** | `api/grpc/` | Generated từ `.proto`. Input + output gRPC. Không viết tay. | `CreateProductRequest` |
| **MQ Event DTO** | `api/messaging/dto/` | Schema event MQ. `record`. | `ProductCreatedEvent` |
| **Command/Query** | `service/command/` | Input trung tính của Service — mọi kênh đều map về đây. `record`. | `CreateProductCommand` |
| **Result** | `service/result/` | Output trung tính của Service — mọi kênh nhận rồi tự map. `record`. | `ProductResult` |
| **JPA Entity** | `persistence/relational/entity/` (hoặc `mssql/entity/`, `postgresql/entity/` khi schema phân kỳ) | Ánh xạ DB. `@Entity`. **Chỉ tồn tại trong `persistence/`**, không bao giờ ra ngoài. | `ProductJpaEntity` |
| **ES Document** | `persistence/search/document/` | Ánh xạ ES. Read-only. Không ra ngoài `persistence/`. | `ProductDocument` |

**Luồng mapping — entity bị "nhốt" trong `persistence/`:**

```
REST:   ProductCreateRequest ──┐
gRPC:   proto Request         ─┼─ MapStruct ──→ Command ──→ ProductService ──→ Result ──┬─ MapStruct ──→ Response (REST)
MQ:     ProductCreatedEvent   ─┘        (service/command/)    (service/result/)          ├─ MapStruct ──→ proto Response
                                               │                      ▲                  └─ ack/reply (MQ)
                                    ProductRepository interface
                                    nhận Command / trả Result
                                               │
                              ┌────────────────┴────────────────┐
                              ▼                                  ▼
                  ProductRelationalRepository         ProductEsRepository
                  [nội bộ: entity ↔ Command/Result]   [nội bộ: document → Result]
                              │
                    ProductJpaEntity (@Entity)
                    (không bao giờ ra khỏi persistence/)
```

**Quy tắc ranh giới (ArchUnit R1–R2 enforce):**
- `Command`/`Result`/`Request`/`Response`/`Event` đều là `record` (R13 enforce).
- **Service chỉ thấy**: `Command` (input), `Result` (output), `ProductRepository` interface. Không import gì từ `persistence/`.
- **Controller/GrpcService/Consumer chỉ thấy**: DTO/proto, `Command`, `Result`. Không import gì từ `persistence/`.
- **JPA Entity và ES Document không bao giờ ra khỏi `persistence/`** — mapping `entity ↔ Command/Result` nằm trong impl.
- Mapper (MapStruct) có **2 vị trí**:
  - `common/mapper/` — map `Request/proto/Event → Command` và `Result → Response/proto` (phục vụ `api/`).
  - Bên trong `persistence/relational/` — map `entity ↔ Command/Result` (nội bộ, không export ra ngoài).

> **Tại sao repository trả `Result`, không trả entity?** (ADR-0002) Khi schema MSSQL và PG phân kỳ,
> chỉ `persistence/` cần thay đổi — Service không đụng. Nếu repository trả entity, Service bị phụ thuộc
> cấu trúc DB và phải refactor khi schema thay đổi.

### 3.2 Dynamic Input — BẮT BUỘC minh họa
- Một `ProductService.create(CreateProductCommand)` được gọi từ 3 kênh: `ProductController` (REST),
  `ProductGrpcService` (gRPC), `ProductConsumer` (MQ). Mỗi kênh có contract riêng (JSON DTO / proto / event
  schema) và **map về cùng `CreateProductCommand`** của Service — KHÔNG share DTO giữa các kênh.
- Bật/tắt từng kênh qua property (`app.inbound.grpc.enabled`, `app.inbound.messaging.enabled`).
- Thêm kênh input mới = thêm 1 class trong `api/`, **không đụng** `service/`.
- Consumer MQ phải **idempotent** (xem §2.5b).

### 3.3 Dynamic Persistence — BẮT BUỘC minh họa (2 trục riêng biệt — CQRS-lite)
**Trục 1 — Write/read-by-id (RDBMS, multi-datasource):**
- `ProductRepository` interface (trong `repository/`) nhận **Command/primitive**, trả **Result** — không expose entity.
  Có **1 implementation** `ProductRelationalRepository` trong `persistence/relational/`.

**Routing 2 chiều (tenant × read/write) — BẮT BUỘC implement sẵn:**
- Mỗi DB (MSSQL, PG) có **primary** (read-write) và **secondary** (read-only replica) → **4 HikariCP pool độc lập**.
- Routing key = `tenant + readOnly flag` → 4 keys: `mssql-primary`, `mssql-secondary`, `pg-primary`, `pg-secondary`.
- `@Transactional` (default) → primary; `@Transactional(readOnly = true)` → secondary — **không cần code thêm ở Service**.
- **BẮT BUỘC bọc `AbstractRoutingDataSource` trong `LazyConnectionDataSourceProxy`**: nếu không, connection
  được acquire trước khi Spring set `readOnly` flag → `isCurrentTransactionReadOnly()` luôn `false` → routing sai.

```
persistence/relational/routing/
  TenantReadWriteRoutingDataSource.java   ← AbstractRoutingDataSource
                                             key = TenantContext.get() + readOnly ? "-secondary" : "-primary"
  TenantContext.java                      ← ThreadLocal; PHẢI clear sau mỗi request
```

```yaml
# application.yml — 4 pool, sizing theo vai trò
app.datasource:
  mssql:
    primary:   { url: ..., hikari: { maximum-pool-size: 20, leak-detection-threshold: 60000 } }
    secondary: { url: ..., hikari: { maximum-pool-size: 30, read-only: true } }
  postgresql:
    primary:   { url: ..., hikari: { maximum-pool-size: 20, leak-detection-threshold: 60000 } }
    secondary: { url: ..., hikari: { maximum-pool-size: 30, read-only: true } }
```

**Giai đoạn 1 (schema giống nhau — implement sẵn):** 1 `EntityManagerFactory`, 1 bộ JPA entity dùng chung.
Routing xảy ra ở tầng **connection** qua `LazyConnectionDataSourceProxy` → `TenantReadWriteRoutingDataSource`.

**Giai đoạn 2 (schema phân kỳ — lộ trình khi cần):** Tách `persistence/relational/mssql/` và
`persistence/relational/postgresql/` mỗi cái có entity riêng + `EntityManagerFactory` riêng, mỗi EMF tự
config primary/secondary datasource của nó. `ProductRelationalRepository` trở thành delegator theo tenant.
**Service không thay đổi gì** vì chỉ thấy interface trả `Result`.

- Liquibase: changelog chung + changelog riêng cho phần cú pháp khác biệt từng DB.
- **Lưu ý replication lag**: secondary có thể chậm hơn primary vài ms → KHÔNG dùng secondary cho "read-after-write"
  trong cùng luồng (vd: save xong rồi đọc lại ngay → phải dùng primary). Đây là trách nhiệm của Service khi quyết định `readOnly`.

**Trục 2 — Search (Elasticsearch, READ-ONLY):**
- `ProductSearchRepository` (interface) có implementation `ProductEsRepository` chỉ **đọc/search**.
- Việc index SQL→ES do **CDC pipeline bên ngoài** đảm nhiệm — template KHÔNG ghi ES, KHÔNG có dual-write.
- `searchProduct(...)` của Service gọi vào search repository này.

Service chỉ phụ thuộc 2 interface trên, không biết MSSQL/PG/ES — thêm/đổi DB không đụng `service/`.

### 3.4 Caching — Redis (BẮT BUỘC) cho logic xử lý
- Dùng **Spring Cache abstraction** (`@Cacheable/@CachePut/@CacheEvict`) với backend **Redis** (distributed),
  để service nhiều instance dùng chung cache. Caffeine có thể làm **L1 local** (optional, two-tier) trước Redis L2.
- Đặt ở tầng `service` (cache kết quả logic/đọc nóng như `getProductById`, `searchProduct` filter phổ biến).
  Cache là **cross-cutting** — không lẫn vào `repository`/`persistence`.
- **CẢNH BÁO multi-tenant (quan trọng):** vì dữ liệu định tuyến theo tenant, **cache key BẮT BUỘC chứa tenant/customer id**
  (vd `product:{tenantId}:{productId}`). Thiếu tenant trong key → KH này thấy dữ liệu KH khác (rò rỉ + sai data).
- Mọi cache phải có **TTL** và (với Redis) chính sách eviction/`maxmemory-policy` — cấm cache vô hạn.
- **Đồng bộ với transaction:** evict/update cache SAU khi commit (dùng `@TransactionalEventListener` hoặc
  `TransactionSynchronization`), không evict giữa transaction → tránh đọc lại giá trị cũ.
- Wiring qua config (`app.cache.type=redis|two-tier|none`); bật/tắt được cho môi trường local/test.
- Kết nối tới **Redis cài sẵn trên server** (host/port/credential qua config ngoài), không nhúng cứng.

---

## 4. Module mẫu phải hiện thực: `Product` (dựa trên `docs/DB_TABLE.md`)

Đọc `docs/DB_TABLE.md`. Hiện thực module **Product** từ các bảng:
`product`, `product_group`, `product_product_group`, `product_unit`, `product_product_unit`.

Yêu cầu (theo taxonomy §3.1b — KHÔNG có class domain model riêng):
- **Không có `model/Product.java`**. Toàn bộ class thuộc 8 loại trong §3.1b.
- **JPA Entity (nội bộ persistence)**: `ProductJpaEntity`, `ProductGroupJpaEntity`, `ProductUnitJpaEntity` — 1 bộ dùng
  chung MSSQL & PG (giai đoạn 1). **Service không bao giờ thấy entity** — chỉ thấy `Command`/`Result`.
- **Service**: `ProductService` chứa business logic (validate giá ≥ 0, normalize tên, gán group, đổi giá...).
  Nhận `CreateProductCommand` / `UpdateProductPriceCommand` (từ mọi kênh). Trả `ProductResult` / `ProductSearchResult`.
  Đây là nơi đặt `@Transactional`. Gọi `ProductRepository` — chỉ thấy interface trả `Result`.
- `ProductGroup` xử lý cây phân cấp (`parent_id`, `level`, `path`). `product_product_group` là quan hệ
  many-to-many; `product_product_unit` là chi tiết đơn vị tính — ánh xạ trong JPA entity, không lộ ra ngoài persistence.
- **Persistence**: JPA entity (MSSQL & PG) + `ProductDocument` (ES, **read-only**) — tất cả nội bộ.
  MapStruct mapper trong `persistence/relational/`: `Command → ProductJpaEntity` (khi save) và `ProductJpaEntity → ProductResult` (khi read).
  MapStruct mapper trong `common/mapper/`: `ProductCreateRequest → Command`, `ProductResult → ProductResponse`.
- Audit fields (`creator/updater/create_time/update_time`, `active`) điền tự động qua JPA Auditing / `AuditorAware`.
- `searchProduct` đọc từ Elasticsearch qua `ProductSearchRepository` → trả `ProductSearchResult`. **CDC ngoài** lo index.

API/Service method mẫu cần có (đủ chứng minh dynamic input + persistence):
- `createProduct`, `updateProductPrice`, `getProductById` (RDBMS qua `ProductRepository`),
  `searchProduct` (Elasticsearch qua `ProductSearchRepository`), `assignProductToGroup`.
- Mỗi method gọi được từ cả REST, gRPC, MQ consumer (MQ consumer idempotent).
- Write đi qua multi-datasource (định tuyến tenant); read-by-id từ RDBMS; search từ ES.
- `getProductById` **cache Redis** (key gồm tenant id, có TTL); `updateProductPrice`/`createProduct`
  **evict cache sau khi commit**. Đây là ví dụ mẫu caching cho logic xử lý.

---

## 4b. Tài liệu Rule Coding kèm theo template (BẮT BUỘC)

Template PHẢI có sẵn bộ tài liệu quy tắc coding trong `docs/` để mọi dev đọc trước khi code.
Tài liệu phải **đi kèm ví dụ từ chính module `Product`** (không nói chung chung), và **map rõ rule nào
được enforce tự động** (Checkstyle/Spotless/ArchUnit) vs rule nào kiểm qua review.

### `docs/CODING_RULES.md` — nội dung tối thiểu

1. **Naming convention**
   - Bảng quy ước: package `lowercase.dot`, Class `PascalCase` (danh từ), method `camelCase` (động từ),
     constant `SCREAMING_SNAKE`, boolean prefix `is/has/should/can`, enum value `SCREAMING_SNAKE`.
   - Intention-revealing names; dùng **ubiquitous language** của domain (Product/ProductGroup/...), cấm tên
     mơ hồ `Manager/Processor/Data/Info/handleItem/processData`.
   - Pick one word per concept: `find` (Optional/List) vs `get` (chắc chắn tồn tại); `create` (không `make/build`);
     class input đặt `...Controller/...GrpcService/...Consumer` (khớp ArchUnit R8).

2. **Functions**: làm một việc, ≤ 20–30 dòng logic; one level of abstraction; ≤ 3 tham số (quá thì dùng
   Command/Query object — chính là `command/` của Service); Command–Query Separation; DRY (knowledge, không phải code trùng tình cờ).

3. **Comments — quy tắc cho Class & Function (BẮT BUỘC)**: nguyên tắc chung giải thích **WHY không phải WHAT**;
   cấm commented-out code, journal/noise comment. Quy ước Javadoc chi tiết cho class/method nằm ngay trong
   `CODING_RULES.md` — xem mục **"Chi tiết mục 3 — Comment Class & Function"** bên dưới (KHÔNG tách file riêng).

4. **Formatting**: dòng ≤ 120 ký tự, indent 4 spaces, import nhóm java→javax→third-party→project, không wildcard;
   class ≤ 200–300 dòng; thứ tự thành phần class (constants → fields → constructor → public → private).
   Ghi rõ: enforce bằng **Spotless + Checkstyle** trong CI.

5. **Error handling**: cây exception `BaseException → BusinessException(errorCode, message, httpStatus)` /
   `SystemException`; throw sớm catch muộn; xử lý tập trung ở `@RestControllerAdvice`; cấm catch `Exception` chung,
   cấm nuốt exception, cấm return null (dùng `Optional`); không dùng exception cho flow control.
   Đính kèm format error response chuẩn (RFC 7807 / envelope — thống nhất với §2.5) + `traceId`.

6. **Logging**: SLF4J + Logback, JSON structured ở prod; bảng log level (ERROR/WARN/INFO/DEBUG/TRACE);
   LUÔN dùng placeholder `{}` (cấm string concat), log exception kèm full stack trace, **cấm log sensitive data**;
   `traceId` qua MDC, propagate qua HTTP header + message header.

7. **Class design & SOLID**: SRP; field `private`, expose behavior; cohesion; tham chiếu `references/solid-principles`.

8. **Objects vs Data Structures**: phân biệt Entity (behavior) vs DTO/Command/Response (data thuần);
   service mới Java 21 → dùng **record** cho DTO/Command/Query/Event.

9. **Java 21 features**: record, sealed, pattern matching, text block, virtual threads — khi nào dùng.

10. **Quy tắc kiến trúc của template (trỏ về §2.3)**: liệt kê R1–R9 và giải thích lý do mỗi rule, kèm
    "vi phạm sẽ fail ở ArchUnit test nào".

11. **Performance & Concurrency** (xem chi tiết §2.10) — phần riêng, BẮT BUỘC.

12. **Database performance** (xem `docs/rules/database-performance.md`) — index, N+1, batch, pool — phần riêng, BẮT BUỘC.

13. **Fault Tolerance & Circuit Breaker** (xem `docs/rules/fault-tolerance.md`) — phần riêng, BẮT BUỘC.

14. **Boy Scout Rule** + **Checklist review** (copy checklist cuối tài liệu, dùng làm template PR review).

> Cho phép tách phần dài thành `docs/rules/*.md` (naming, error-handling, logging, architecture, performance,
> database-performance, **fault-tolerance**) và để `CODING_RULES.md` làm mục lục. **Quy tắc comment class/function KHÔNG tách —
> nằm trực tiếp trong `CODING_RULES.md` (mục 3).** Mỗi rule tự động phải ghi công cụ enforce tương ứng.

### Chi tiết mục 3 — Comment Class & Function (nội dung NẰM TRONG `CODING_RULES.md`, không tách file riêng)

> Nguyên tắc nền: code tự diễn đạt là chính; comment giải thích **WHY/ý định/ràng buộc**, không lặp lại WHAT.
> Comment viết bằng tiếng Việt hoặc Anh nhất quán theo team; thuật ngữ domain dùng đúng (ubiquitous language).

**A. Class — Javadoc BẮT BUỘC cho mọi class/interface public:**
- Một câu mô tả **trách nhiệm** của class (theo SRP — class làm gì, đại diện cho gì trong domain).
- Nêu vai trò trong kiến trúc nếu có ý nghĩa (vd "Inbound adapter REST cho Product", "Service xử lý nghiệp vụ
  Product", "Outbound repository RDBMS"). Với interface port: ghi rõ là contract gì.
- Ghi chú ràng buộc quan trọng: thread-safety (vd "Stateless, thread-safe"), tenant-aware, transaction boundary.
- KHÔNG mô tả implementation detail (để ở method); KHÔNG journal/lịch sử thay đổi (đã có git).

```java
/**
 * Xử lý nghiệp vụ vòng đời sản phẩm: tạo, đổi giá, gán nhóm.
 * Stateless & thread-safe — được gọi đồng thời từ REST/gRPC/MQ.
 * Là nơi duy nhất mở @Transactional cho luồng ghi sản phẩm.
 */
@Service
public class ProductService { ... }
```

**B. Function/Method — quy tắc theo mức độ hiển thị:**
- **Public method**: Javadoc BẮT BUỘC, gồm:
  - Một câu mô tả **ý định** (làm gì + vì sao, không mô tả từng dòng).
  - `@param` cho mỗi tham số (ý nghĩa, ràng buộc/giá trị hợp lệ).
  - `@return` (ý nghĩa kết quả; nói rõ khi nào trả `Optional.empty()`/list rỗng).
  - `@throws` cho mỗi exception có thể ném ra (đặc biệt `BusinessException` + điều kiện ném).
  - Ghi chú side effect quan trọng: publish event, evict cache, gọi external, yêu cầu idempotency.
- **Private/helper method**: KHÔNG bắt buộc Javadoc nếu tên đã đủ rõ; chỉ thêm comment khi logic phức tạp
  (giải thích thuật toán/quyết định, vẫn là WHY).
- **Getter/setter/override hiển nhiên**: KHÔNG comment (noise). `@Override` không cần Javadoc trừ khi đổi hợp đồng.

```java
/**
 * Đổi giá bán của sản phẩm và phát sự kiện thay đổi giá.
 * Đánh index search do CDC ngoài đảm nhiệm (không ghi ES tại đây).
 *
 * @param command thông tin đổi giá; giá mới phải ≥ 0
 * @return sản phẩm sau khi cập nhật
 * @throws ProductNotFoundException nếu không tồn tại sản phẩm theo id trong tenant hiện tại
 * @throws InvalidPriceException    nếu giá mới âm
 */
public ProductResponse updateProductPrice(UpdateProductPriceCommand command) { ... }
```

**C. Comment trong thân hàm:** chỉ khi giải thích quyết định không hiển nhiên (vd "Dùng pessimistic lock vì
tránh oversell khi nhiều kênh ghi đồng thời"), TODO kèm mã ticket, hoặc cảnh báo hậu quả. Cấm comment lặp code.

**D. Mức enforce:**
- Checkstyle bật rule yêu cầu Javadoc cho **class & method public** (vd `MissingJavadocType`, `MissingJavadocMethod`
  scope=public), và `JavadocMethod` kiểm `@param/@return/@throws` khớp chữ ký → fail CI nếu thiếu.
- Chất lượng nội dung comment (WHY thay vì WHAT) kiểm qua **code review** (đưa vào checklist PR).

### `docs/rules/performance.md` — Performance & Concurrency rule (BẮT BUỘC)

> Nguyên tắc nền: **Đo trước khi tối ưu** (Profile → Identify → Fix → Verify). Cấm tối ưu theo phỏng đoán.
> Mọi ví dụ minh họa bằng `Product`/multi-datasource/ES của template.

1. **Thread pool & Executor**
   - CẤM dùng default `SimpleAsyncTaskExecutor` cho `@Async`; phải định nghĩa `ThreadPoolTaskExecutor` riêng,
     `@Async("...")` luôn chỉ định tên executor.
   - **Tách pool** I/O-bound vs CPU-bound; sizing: CPU-bound `N_cpu+1`, I/O-bound `N_cpu×(1+wait/compute)`.
   - Queue capacity hữu hạn (cấm unbounded → OOM) + rejection policy (`CallerRunsPolicy` mặc định).
   - **Java 21**: ưu tiên **Virtual Threads** cho I/O-bound (Spring Boot 3.2+) thay vì tự sizing pool.

2. **@Async + @Transactional (SAFETY)**: `@Transactional` KHÔNG propagate sang async thread → side effect
   sau commit dùng `@TransactionalEventListener`, không gọi async trong cùng transaction. `@Async` gọi nội bộ
   cùng class bị bypass proxy → tách class riêng.

3. **Concurrency safety**: CẤM mutable field trong singleton bean (`@Service`) → dùng `final` + immutable hoặc
   `Atomic*`/`ConcurrentHashMap`/`CopyOnWriteArrayList`; dùng `DateTimeFormatter` (cấm `SimpleDateFormat` shared);
   `java.time.*` thay `java.util.Date`. Kèm bảng anti-pattern (race condition, deadlock, double-checked locking thiếu `volatile`).

4. **ThreadLocal / tenant context (SAFETY)**: vì template dùng multi-datasource routing theo tenant qua context —
   ThreadLocal PHẢI `remove()` trong `finally`/`afterCompletion` (thread pool tái dùng thread → leak + rò rỉ tenant
   sang request khác). **Java 21**: cân nhắc `ScopedValue`.

5. **Parallel processing**: parallel stream CHỈ cho CPU-bound, stateless, dataset lớn, source splitable
   (ArrayList/array) — CẤM cho I/O (gọi ES/DB/API) và trong servlet thread (chiếm `commonPool`). Dùng `Collector`,
   không mutate shared collection. I/O fan-out dùng `CompletableFuture` + executor riêng + timeout.

6. **Caching (Redis)**: distributed cache qua Spring Cache + Redis (Caffeine L1 optional); mọi cache có TTL +
   `maxmemory-policy` (cấm unbounded → OOM); **key BẮT BUỘC chứa tenant id** (multi-datasource — tránh rò rỉ KH);
   xử lý cache stampede/penetration; evict đồng bộ SAU commit (không evict trước commit).

7. **API layer**: list API **bắt buộc phân trang** (cấm trả toàn bộ dataset — đặc biệt search ES); DTO chỉ trả
   field cần thiết; bật response compression; HTTP client (gọi service khác) có connection pool + timeout.

8. **Serialization**: ObjectMapper tối ưu — `WRITE_DATES_AS_TIMESTAMPS` off, `FAIL_ON_UNKNOWN_PROPERTIES` off,
   `JsonInclude.NON_NULL`, `JavaTimeModule`; payload reduction qua `@JsonView`/`@JsonIgnore`.

9. **Memory & GC (vận hành)**: container dùng `-XX:MaxRAMPercentage` thay `-Xmx` cố định; G1GC + `MaxGCPauseMillis`;
   bật JFR/GC log ở prod; bảng memory-leak pattern (static collection, ThreadLocal, listener, large session object).

> Checklist performance (copy từ skill) đưa vào cuối tài liệu để dùng khi review PR.

### `docs/rules/database-performance.md` — Database performance rule (BẮT BUỘC)

> Phần này bù cho khoảng trống: skill performance của team cố ý loại trừ DB, nhưng template nặng về data
> (multi-datasource MSSQL+PG + ES) nên rule DB là bắt buộc. Ví dụ minh họa bằng các bảng trong `docs/DB_TABLE.md`.

1. **Indexing**
   - Mọi cột dùng trong `WHERE`/`JOIN`/`ORDER BY` thường xuyên phải có index; FK (`product_id`, `product_group_id`,
     `product_unit_id`) phải có index (MSSQL không tự tạo index cho FK).
   - Cột lọc/sort phổ biến: `com_id`, `code`, `bar_code`, `normalized_name`, `parent_id`/`path` (cây group),
     `active`/`status` → cân nhắc composite index theo thứ tự selectivity (vd `(com_id, active, code)`).
   - Khai báo index trong **Liquibase** (per-DB nếu cú pháp khác). Tránh over-index (chậm write).
   - Full-text/search nặng → đẩy sang **Elasticsearch**, không ép RDBMS làm `LIKE '%...%'`.

2. **N+1 query (cấm)**
   - Mặc định association là `LAZY`; lấy quan hệ bằng **fetch join** (`JOIN FETCH`) hoặc **`@EntityGraph`**,
     KHÔNG lặp truy vấn trong vòng lặp (vd load `Product` rồi lặp lấy `ProductProductUnit` từng cái).
   - Bật `hibernate.default_batch_fetch_size` (vd 100) để gom lazy load.
   - Có công cụ phát hiện N+1 trong test (vd đếm SQL bằng datasource-proxy / Hibernate statistics) — fail nếu vượt ngưỡng.
   - Đọc list chỉ cần vài field → dùng **projection/DTO query**, không load full entity.

3. **Batch insert/update**
   - **Quyết định dự án: giữ `int identity` (auto-increment) làm PK** cho cả MSSQL & PG (PG dùng `IDENTITY`/`serial`).
     Đây là chốt chính thức, KHÔNG đổi sang SEQUENCE.
   - **Hệ quả phải nắm rõ:** với `GenerationType.IDENTITY`, Hibernate **KHÔNG gom được JDBC batch insert**
     (mỗi insert round-trip lấy id sinh ra). `hibernate.jdbc.batch_size` vẫn hữu ích cho **batch UPDATE/DELETE**
     và khi save entity đã có id.
   - **Quy tắc cho bulk insert (BẮT BUỘC):** khi cần chèn số lượng lớn (import, đồng bộ), **KHÔNG** dùng vòng lặp
     `repository.save()` — dùng **`JdbcTemplate.batchUpdate`** hoặc `INSERT ... SELECT` native để gom thật sự.
     Ghi rõ pattern này trong `database-performance.md` kèm ví dụ cho `product`/`product_product_unit`.
   - Batch update qua JPA: chia chunk + `flush()/clear()` `EntityManager` định kỳ tránh phình persistence context (OOM).
   - Cấu hình `order_inserts=true`, `order_updates=true`, `batch_size` (vd 50–100) cho phần update/delete.

4. **Connection pool (HikariCP) — 4 pool độc lập (primary + secondary × MSSQL + PG)**
   - Mỗi server (MSSQL primary, MSSQL secondary, PG primary, PG secondary) có **pool riêng** — 4 pool tổng cộng.
     Sizing độc lập; secondary pool thường lớn hơn primary vì read traffic cao hơn.
   - Sizing theo công thức `pool = (core_count × 2) + effective_spindle_count` rồi đo lại; tránh pool quá lớn gây thrash DB.
   - Cấu hình `maximumPoolSize`, `minimumIdle`, `connectionTimeout`, `maxLifetime` (< timeout phía DB/firewall),
     `leakDetectionThreshold` để bắt connection leak. Pool secondary đặt `read-only: true`.
   - **`LazyConnectionDataSourceProxy` bắt buộc** bọc `AbstractRoutingDataSource` — không có thì routing
     `readOnly` sai (connection acquire trước khi Spring set flag). Đây là lỗi phổ biến khi setup multi-datasource.

5. **Transaction & khác**
   - Transaction ngắn nhất có thể; KHÔNG gọi external (API/MQ) bên trong transaction DB đang mở.
   - Read-only query đánh dấu `@Transactional(readOnly = true)` (gợi ý optimizer + tránh dirty checking).
   - **Pagination bắt buộc** cho list; với offset lớn ưu tiên **keyset/seek pagination** thay `OFFSET` lớn.
   - Tránh distributed transaction giữa 2 datasource — thiết kế theo tenant để 1 request chỉ chạm 1 RDBMS.
   - Statement timeout + query log chậm (slow query) bật ở môi trường non-prod để phát hiện sớm.

> Checklist DB performance đưa vào cuối tài liệu để dùng khi review PR (đặc biệt review migration/Liquibase + query mới).

### `docs/rules/fault-tolerance.md` — Fault Tolerance & Circuit Breaker rule (BẮT BUỘC)

> Nguyên tắc nền: **fail fast, fallback rõ ràng, không để lỗi lan rộng**. Circuit breaker là lớp bảo vệ
> cuối cùng trước cascade failure. Mọi ví dụ minh họa bằng module `Product` và outbound call của template.

1. **Phạm vi áp dụng — chỉ outbound network call**
   - **Áp dụng**: gọi external service qua HTTP/REST (payment gateway, pricing service, inventory API, v.v.).
   - **KHÔNG áp dụng**: inbound REST (Controller), database call (HikariCP + timeout đã đủ), Kafka consumer
     (có retry/DLQ riêng — ADR-0005), internal method call trong cùng service (không có network).
   - Lý do: circuit breaker giải quyết vấn đề network call chậm/lỗi, không phải local computation.

2. **3 lớp kết hợp BẮT BUỘC — thứ tự quan trọng**
   - Thứ tự decorator: `TimeLimiter (ngoài) → CircuitBreaker → Retry (trong)`.
   - **TimeLimiter**: fail fast sau timeout thay vì chờ TCP timeout (mặc định 5s). Method phải return `CompletableFuture`.
   - **CircuitBreaker**: sau ngưỡng failure rate (mặc định 50%), mở circuit 30s → fallback ngay, không gọi external.
   - **Retry**: exponential backoff cho transient error; KHÔNG retry 4xx (lỗi client, retry vô ích).
   - Thiếu một trong 3: TimeLimiter thiếu → thread chờ lâu; CircuitBreaker thiếu → retry bão hòa external; Retry thiếu → transient error không tự hồi phục.

3. **Vị trí đặt annotation — outbound adapter, KHÔNG phải Service**
   ```java
   // ĐÚNG — outbound adapter trong api/ hoặc common/client/
   @CircuitBreaker(name = "externalPayment", fallbackMethod = "paymentFallback")
   @Retry(name = "externalPayment")
   @TimeLimiter(name = "externalPayment")
   public CompletableFuture<PaymentResult> callPaymentGateway(PaymentRequest req) { ... }

   // SAI — đặt trên Service
   @Service
   public class ProductService {
       @CircuitBreaker(...)  // KHÔNG — Service không biết circuit breaker tồn tại
       public ProductResult createProduct(CreateProductCommand cmd) { ... }
   }
   ```
   Service chỉ nhận `BusinessException(503)` khi circuit mở — không biết cơ chế bên dưới.

4. **Fallback phải rõ ràng — không silent fail**
   - Write operation (payment, order): **luôn throw `BusinessException`** — không trả default value giả.
   - Read/enrichment không critical: có thể trả partial result / cached value + log WARN.
   - Log trong fallback: level WARN (circuit mở = bất thường recoverable), kèm tên circuit + exception type.
   - Không nuốt exception trong fallback cho write — caller phải biết operation thất bại.

   ```java
   // Fallback cho write — throw rõ
   private CompletableFuture<PaymentResult> paymentFallback(PaymentRequest req, Throwable ex) {
       log.warn("Circuit open for externalPayment: {}", ex.getMessage());
       return CompletableFuture.failedFuture(
           new BusinessException("PAYMENT_SERVICE_UNAVAILABLE", "Dịch vụ thanh toán tạm thời không khả dụng", HttpStatus.SERVICE_UNAVAILABLE));
   }

   // Fallback cho read enrichment — partial result OK
   private CompletableFuture<PricingInfo> pricingFallback(ProductId id, Throwable ex) {
       log.warn("Circuit open for pricingService, using default pricing: {}", ex.getMessage());
       return CompletableFuture.completedFuture(PricingInfo.defaultPricing());
   }
   ```

5. **Instance riêng cho từng external service**
   - KHÔNG dùng 1 config chung — mỗi external service có SLA khác nhau.
   - Đặt tên instance theo external service: `externalPayment`, `externalInventory`, `externalPricing`.
   - `ignore-exceptions` phải chứa `BusinessException` — lỗi nghiệp vụ không tính là circuit failure.

6. **Retry — KHÔNG retry 4xx**
   - Retry chỉ cho transient error: `IOException`, `TimeoutException`, 503 Service Unavailable.
   - KHÔNG retry: 4xx (BadRequest, Unauthorized, NotFound) — lỗi client, retry không giải quyết được.
   - Max retry ≤ 3 với exponential backoff; tổng thời gian retry < TimeLimiter timeout.

7. **Gotcha — 3 lỗi phổ biến**
   - **Self-invocation bypass**: annotation `@CircuitBreaker` KHÔNG hoạt động khi gọi từ cùng class (Spring AOP proxy bị bypass) → outbound call phải ở class riêng, inject vào.
   - **AOP thiếu silent fail**: thiếu `spring-boot-starter-aop` → annotation bị bỏ qua hoàn toàn, không báo lỗi — test circuit breaker trong integration test.
   - **CompletableFuture bắt buộc cho TimeLimiter**: method sync không dùng được `@TimeLimiter` → wrap bằng `CompletableFuture.supplyAsync(...)`.

8. **Observability**
   - Resilience4j tự expose Micrometer metrics: `resilience4j_circuitbreaker_state` (CLOSED/OPEN/HALF_OPEN),
     `resilience4j_circuitbreaker_failure_rate`, `resilience4j_circuitbreaker_calls_total`.
   - Actuator `/actuator/health` + `management.health.circuitbreakers.enabled=true` → trạng thái từng circuit.
   - **Alert bắt buộc**: khi `resilience4j_circuitbreaker_state = OPEN` → cảnh báo oncall.

> Enforce: toàn bộ kiểm qua **code review + integration test** — không có tool tự động phát hiện thiếu circuit breaker.
> Checklist fault tolerance đưa vào cuối tài liệu và vào PR review template.

### 2.12 Fault Tolerance — Circuit Breaker cho outbound REST (BẮT BUỘC, ADR-0012)

Áp dụng **Resilience4j** cho mọi outbound HTTP call sang external service. Không áp dụng cho inbound REST,
database call, hay Kafka consumer (đã có cơ chế riêng).

**3 lớp kết hợp** theo thứ tự `TimeLimiter → CircuitBreaker → Retry`:
- **TimeLimiter**: fail fast sau N giây thay vì chờ TCP timeout.
- **CircuitBreaker**: sau ngưỡng failure rate, mở circuit và fallback ngay — không gọi external nữa.
- **Retry**: với exponential backoff cho transient error (connection refused, 503); KHÔNG retry 4xx.

**Vị trí đặt annotation — outbound adapter trong `api/` hoặc `common/client/`:**
```java
@CircuitBreaker(name = "externalPayment", fallbackMethod = "paymentFallback")
@Retry(name = "externalPayment")
@TimeLimiter(name = "externalPayment")
public CompletableFuture<PaymentResult> processPayment(PaymentRequest request) { ... }

private CompletableFuture<PaymentResult> paymentFallback(PaymentRequest request, Throwable ex) {
    // throw BusinessException(503) hoặc trả cached/default value tùy mức độ critical
    return CompletableFuture.failedFuture(
        new BusinessException("PAYMENT_SERVICE_UNAVAILABLE", "...", HttpStatus.SERVICE_UNAVAILABLE));
}
```

Service **không biết** circuit breaker — chỉ nhận `BusinessException` nếu circuit mở.

**Cấu hình mẫu** (mỗi external service có instance riêng, không dùng chung):
```yaml
resilience4j:
  circuitbreaker.instances.externalPayment:
    sliding-window-size: 10
    failure-rate-threshold: 50        # mở circuit khi ≥ 50% lỗi
    slow-call-duration-threshold: 3s
    slow-call-rate-threshold: 80
    wait-duration-in-open-state: 30s
    permitted-number-of-calls-in-half-open-state: 5
    automatic-transition-from-open-to-half-open-enabled: true
    ignore-exceptions: [ com.company.common.exception.BusinessException ]
  retry.instances.externalPayment:
    max-attempts: 3
    wait-duration: 500ms
    exponential-backoff-multiplier: 2
    ignore-exceptions: [ org.springframework.web.client.HttpClientErrorException ]
  timelimiter.instances.externalPayment:
    timeout-duration: 5s
  bulkhead.instances.externalPayment:
    max-concurrent-calls: 20
```

**Observability tự động**: Resilience4j tự expose `resilience4j_circuitbreaker_state` qua Micrometer →
Prometheus/Grafana; Actuator `/actuator/health` hiển thị trạng thái circuit. Alert khi circuit chuyển OPEN.

**Lưu ý quan trọng:**
- `@TimeLimiter` yêu cầu method return `CompletableFuture` — wrap nếu method hiện tại là sync.
- Annotation không hoạt động khi gọi internal (self-invocation proxy bypass) — outbound call phải ở class riêng.
- `spring-boot-starter-aop` bắt buộc trong classpath; thiếu thì annotation bị bỏ qua không báo lỗi.

> Chi tiết config, fallback strategy, và khi không dùng circuit breaker: `docs/ADR/0012`.

---

## 5. Sản phẩm bàn giao (Deliverables)

1. Toàn bộ source theo cấu trúc §3, build `mvn clean verify` PASS (gồm ArchUnit + coverage gate).
2. **On-premise (KHÔNG Docker):** fat JAR build bằng `mvn package`; `deploy/` gồm script chạy + mẫu systemd unit
   + `application-prod.yml.example`. App kết nối tới hạ tầng cài sẵn trên server (MSSQL, PostgreSQL, Elasticsearch 9.x,
   Kafka, Redis, Logstash, APM Server, Kibana) qua config ngoài — README ghi rõ các property/env cần set.
3. Liquibase changelog tạo schema cho cả MSSQL và PostgreSQL từ `docs/DB_TABLE.md` (changelog chung + phần riêng theo DB).
4. Ít nhất: REST controller + gRPC service + MQ consumer (idempotent) cho `Product` (dynamic input);
   `ProductRepository` (relational, multi-datasource MSSQL+PG) + `ProductSearchRepository` (ES read-only).
5. Test: unit (service), integration với **shared test instances** (MSSQL + PG + ES + MQ + Redis, profile `test`,
   có cách ly dữ liệu §2.6), **ArchUnit cho toàn bộ R1–R16 (§2.3 + §2.3b, ADR-0011)**, test multi-datasource routing, test idempotency consumer.
   Config static analysis: `checkstyle.xml`, `pmd.xml`, `spotbugs-exclude.xml` kèm theo root project.
6. CI pipeline mẫu (GitHub Actions hoặc GitLab CI): build, lint, test (kết nối shared test instances qua secret/env —
   integration test skip nếu endpoint không có), coverage gate, đóng gói fat JAR artifact. **Không build Docker image.**
7. `docs/ARCHITECTURE.md`. **ADR đã có sẵn và là CHUẨN BẮT BUỘC** — xem `docs/ADR/` (0001–0012, index ở
   `docs/ADR/README.md`). KHÔNG tự viết lại / diễn giải khác. ARCHITECTURE.md phải **trỏ tới** và **nhất quán
   tuyệt đối** với các ADR này; nếu phát sinh quyết định MỚI ngoài 12 ADR, thêm ADR-0013+ theo đúng format Nygard, không sửa ADR cũ.
8. `README.md`: cách clone → đổi tên service → thêm module mới → bật/tắt kênh input → đổi DB persistence.
9. **`docs/CODING_RULES.md`** (gồm cả quy tắc comment class/function ở mục 3; + `docs/rules/*.md` gồm naming,
   error-handling, logging, architecture, **performance**, **database-performance**, **fault-tolerance**) theo §4b — có ví dụ từ
   module `Product`, ghi rõ rule nào enforce tự động vs review.
   `CONTRIBUTING.md` + checklist Definition of Done (§2) để team tự kiểm trước khi merge.
10. Script hoặc hướng dẫn "tạo module mới" (nhân bản skeleton api/service/repository/persistence).

---

## 6. Ràng buộc khi sinh code

- **`docs/ADR/` (0001–0012) là SOURCE OF TRUTH cho mọi quyết định kiến trúc.** Đọc toàn bộ ADR TRƯỚC khi sinh code.
  Khi prompt và ADR có vẻ khác nhau, **ADR thắng**. Mọi code/config/docs sinh ra phải tuân thủ ADR; cấm đưa ra
  lựa chọn kiến trúc mâu thuẫn với ADR (vd thêm Docker — trái ADR-0009; dùng Testcontainers — trái ADR-0010;
  ghi Elasticsearch trong service — trái ADR-0004; đổi PK sang SEQUENCE — trái ADR-0007; bỏ static analysis —
  trái ADR-0011; bỏ circuit breaker — trái ADR-0012). Quyết định mới → ADR mới (0013+).
- Không ép DDD/rich domain. Nhưng input KHÔNG được gọi thẳng persistence impl, Service chỉ biết Repository
  interface — nếu vi phạm 2 điều này, ArchUnit phải fail (đây là tính năng, không phải bug).
- Ưu tiên **constructor injection**, immutable nơi hợp lý, `record` cho DTO.
- Mọi public API (REST/gRPC) có contract rõ ràng + versioning strategy (vd `/api/v1`, proto package version).
- Không over-engineer: ưu tiên đơn giản, dễ đọc; chỉ trừu tượng hóa ở Input và Persistence.
- Code, tên class, commit theo tiếng Anh; tài liệu (`docs/*`) có thể song ngữ.
- Giải thích các quyết định kiến trúc quan trọng trong ADR, đừng chỉ sinh code.

---

## 7. Thứ tự thực hiện đề xuất (để AI tự lập kế hoạch)

0. **Đọc toàn bộ `docs/ADR/` (0001–0012)** — đây là chuẩn ràng buộc; mọi bước sau phải tuân thủ.
1. Khởi tạo skeleton Maven + cấu trúc package (api/service/repository/persistence/common/config) + pom + **ArchUnit R1–R16 (fail-fast)** + config `checkstyle.xml`/`pmd.xml`/`spotbugs-exclude.xml`.
2. Model `Product` + `ProductRepository` + `ProductSearchRepository` interface + `ProductService` (logic) + Command type — unit test Service trước.
3. DTO theo từng kênh + MapStruct mapping về Command.
4. Persistence: 1 bộ JPA entity + `ProductRelationalRepository` + **multi-datasource routing (MSSQL+PG)** + Liquibase; `ProductEsRepository` (read-only).
5. Input: REST + OpenAPI; gRPC + proto; MQ consumer + **idempotency store** — cả 3 gọi cùng Service.
6. Cross-cutting: **Redis cache** (key theo tenant, evict sau commit) + tenant context propagation.
7. **Fault tolerance**: thêm `resilience4j-spring-boot3` + `spring-boot-starter-aop`; implement outbound client
   mẫu trong `common/client/` với `@CircuitBreaker` + `@Retry` + `@TimeLimiter`; fallback rõ ràng; config
   instance riêng per external service trong `application.yml`; bật `management.health.circuitbreakers.enabled=true`.
8. Config: profiles, security baseline, **observability mặc định (Logstash encoder + Elastic APM self-attach)** +
   interface chừa cho OTel sau, datasource routing, redis wiring.
9. Integration tests (shared test instances MSSQL+PG+ES+MQ+Redis, profile `test` + cách ly dữ liệu) + routing test + idempotency test + cache/tenant-isolation test + **circuit breaker test (mô phỏng external service lỗi → verify fallback + circuit OPEN)** + coverage gate + CI pipeline.
10. Docs: ARCHITECTURE.md, ADR, README, CONTRIBUTING, **CODING_RULES.md + docs/rules/** (gồm `fault-tolerance.md`) + hướng dẫn nhân bản module.

> **Kết quả mong đợi:** một team member clone repo, set config trỏ tới hạ tầng on-prem (hoặc instance test),
> `mvn verify` rồi chạy fat JAR qua `deploy/start.sh` là có service chạy được; muốn thêm module mới chỉ cần copy skeleton `Product`; muốn thêm datasource/tenant hay đổi loại
> search chỉ cần đụng `persistence/` + config; muốn thêm kênh input chỉ cần thêm class trong `api/` —
> **không đụng `service/`**. Mọi ranh giới được ArchUnit canh giữ.
