# ADR-0502: Enforce ranh giới kiến trúc và coding rules bằng ArchUnit (R1–R18) + Checkstyle/PMD/SpotBugs

- Status: Accepted
- Date: 2026-06-15
- Deciders: Technical Leader + team

## Context

Clean Architecture có chọn lọc (ADR-0101) chỉ có giá trị scale nếu các ranh giới presentation/application/domain/infrastructure được giữ vững theo
thời gian. Song song đó, coding convention (`CODING_RULES.md`) cũng cần cơ chế tự động để không bị xói mòn
khi team đông và dự án lớn. Convention bằng văn bản dễ bị vi phạm nếu chỉ dựa vào code review.

Cần **phân tầng rõ ràng** công cụ nào enforce phần nào:
- **ArchUnit**: cấu trúc bytecode — package dependency, annotation, modifier, class hierarchy. Không biết comment/format.
- **Checkstyle**: format source code — Javadoc presence, naming format, line length, method length.
- **PMD**: complexity, copy-paste, null assignment, anti-pattern tĩnh.
- **SpotBugs**: bug pattern tĩnh — null dereference, resource leak, security vulnerability.
- **Code review**: phần ngữ nghĩa — tên tiết lộ ý định, comment là WHY không phải WHAT.

## Decision

### ArchUnit — fail build khi vi phạm (chạy trong CI)

Mỗi rule dưới đây phải có **một ArchUnit test cụ thể**. R15–R16 dùng sẵn `GeneralCodingRules.*`.

**Dependency Rule — presentation → application → domain ← infrastructure:**
- R1. Tầng **presentation** (`presentation.web`, `presentation.grpc`, `presentation.messaging`) **CẤM** truy cập `domain` hoặc `infrastructure`
  trực tiếp — phải đi qua `application`.
- R2. Tầng **application** **CẤM** import implementation infrastructure (`infrastructure..`) — chỉ được phụ thuộc
  **interface** trong `domain`.
- R3. `infrastructure` **CẤM** phụ thuộc `presentation` (chỉ đi 1 chiều).

**Tách repository write/search (SOLID — ISP):**
- R4. Interface trong `domain` phải kết thúc bằng `Repository`; chỉ định nghĩa ở package `domain.*`.
- R5. Class hiện thực `ProductRepository` (ghi/đọc-theo-ID) **chỉ** được nằm trong `infrastructure.relational`.
- R6. Class hiện thực `ProductSearchRepository` (search) **chỉ** được nằm trong `infrastructure.search`.
- R7. `infrastructure.search` (Elasticsearch) là **read-only** — CẤM expose method ghi/xóa.

**Quy ước chung:**
- R8. Controller kết thúc `Controller`, gRPC service kết thúc `GrpcService`, consumer kết thúc `Consumer`;
  mỗi class presentation chỉ phụ thuộc đúng các interface trong `application`.
- R9. `@Transactional` chỉ xuất hiện ở tầng `application` (không ở `presentation`/`infrastructure`).

**Coding rules — constructor injection, logger, stateless, record, exception, output stream:**
- R10. CẤM `@Autowired` trên **field** toàn codebase — bắt buộc constructor injection.
- R11. Field kiểu `org.slf4j.Logger` phải `private static final` trong mọi class.
- R12. Field trong class annotated `@Service` phải là `final` — stateless singleton, thread-safe khi gọi
  đồng thời từ REST/gRPC/MQ.
- R13. Class trong package `command` hoặc tên kết thúc `Command`/`Response`/`Query`/`Event` phải là `record`
  (Java 21) — không dùng class + Lombok cho object data thuần.
- R14. Class tên kết thúc `Exception` phải kế thừa `BaseException`.
- R15. Cấm truy cập `System.out`, `System.err`, `Throwable.printStackTrace()` — dùng SLF4J.
  *(Dùng `GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS`)*
- R16. Cấm dùng `java.util.logging`; cấm throw `Exception`/`RuntimeException` chung — dùng exception trong `domain/exception/` (`NotFoundException`, `BadRequestException`, `SystemException`, ...).
  *(Dùng `GeneralCodingRules.NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING` + `NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS`)*
- R17. `@Service` có > 10 public method → build fail. SRP guard: nhiều public method là tín hiệu service đang lo quá nhiều
  việc → tách service (xem ADR-0102). Custom `ArchCondition` dùng `JavaModifier.PUBLIC`.
- R18. Mọi REST endpoint public có HTTP mapping annotation phải có `@Operation` để OpenAPI không bị bỏ sót
  (xem ADR-0016).

---

### Checkstyle — enforce source code format & Javadoc (fail build)

Config: `checkstyle.xml` ở root; chạy qua `maven-checkstyle-plugin`.

| Rule | Cấu hình | Lý do |
|------|----------|-------|
| `MissingJavadocType` | scope=public | Javadoc bắt buộc cho mọi class/interface public |
| `MissingJavadocMethod` | scope=public | Javadoc bắt buộc cho mọi method public |
| `JavadocMethod` | validateThrows=true | `@param`/`@return`/`@throws` phải khớp chữ ký |
| `MethodLength` | max=30, countEmpty=false | Method ≤ 30 dòng logic |
| `LineLength` | max=120 | Dòng ≤ 120 ký tự |
| `AvoidStarImport` | — | Cấm wildcard import |
| `ImportOrder` | groups=java,javax,org,com | Thứ tự java→javax→third-party→project |
| `MagicNumber` | ignoreNumbers=-1,0,1,2 | Cấm magic number — dùng constant/enum |
| `ConstantName` | `^[A-Z][A-Z0-9]*(_[A-Z0-9]+)*$` | Hằng số SCREAMING_SNAKE |
| `TypeName`, `MethodName`, `LocalVariableName` | PascalCase / camelCase | Naming convention |
| `RegexpSingleline` | `\s+$` | Cấm trailing whitespace |

Spotless (google-java-format) bổ sung: indent 4 spaces, dấu ngoặc, line ending — `mvn spotless:apply` fix tự động.

---

### PMD — enforce complexity & anti-pattern (HIGH → fail; MEDIUM → warn)

Config: `pmd.xml` ở root; chạy qua `maven-pmd-plugin`. Exclude generated code MapStruct bằng `pmd-exclusions.properties`.

| Rule | Ngưỡng | Lý do |
|---|---|---|
| `CyclomaticComplexity` | method ≤ 10, class ≤ 50 | Method phức tạp khó test/maintain |
| `TooManyFields` | max=15 | Class quá nhiều field thường vi phạm SRP |
| `TooManyMethods` | max=25 | Tín hiệu cần tách class |
| CPD (copy-paste detector) | minimumTokens=100 | DRY — phát hiện đoạn code lặp ≥ ~5 dòng |
| `AvoidCatchingGenericException` | — | Cấm `catch (Exception e)` chung |
| `NullAssignment` | — | Cấm gán null — dùng `Optional` |
| `CloseResource` | — | Stream/connection phải close |
| `UnusedImports`, `UnusedLocalVariable` | — | Giữ code sạch |
| `JUnitTestsShouldIncludeAssert` | — | Test phải có assert |
| Ruleset security | `category/java/security.xml` | SQL injection pattern, hardcoded credential, weak random |

---

### SpotBugs — detect bug pattern tĩnh (HIGH → fail; MEDIUM → warn)

Config: `spotbugs-exclude.xml`; chạy qua `spotbugs-maven-plugin` + `find-sec-bugs` plugin.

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
SpotBugs chạy chậm (~30s/module) — trong CI có thể tách job riêng song song với unit test.

---

### Ánh xạ tổng quát — mỗi công cụ enforce đúng việc của nó

| Loại rule | Công cụ |
|---|---|
| Ranh giới package, dependency hướng | ArchUnit R1–R9 |
| Coding convention structural (annotation, modifier, hierarchy) | ArchUnit R10–R18 |
| Javadoc presence, method length, naming format, magic number | Checkstyle |
| Complexity, copy-paste, generic exception, null assignment | PMD |
| Bug pattern, null dereference, resource leak, security | SpotBugs |
| Comment chất lượng (WHY), tên ngữ nghĩa, ubiquitous language | **Code review** |

---

### Phần KHÔNG tự động enforce được — bắt buộc code review

| Hạng mục | Lý do không tự động |
|---|---|
| Comment chất lượng (WHY vs WHAT) | Bytecode/AST không biết ngữ nghĩa |
| Tên tiết lộ ý định (ngữ nghĩa) | Format đúng nhưng tên vô nghĩa vẫn qua Checkstyle |
| Ubiquitous language | Không biết domain |
| Logic idempotency đúng | Semantic, không phải structure |
| Thread-safety logic | ArchUnit bắt mutable field; logic đúng phải review |

## Consequences

**Tích cực:**
- R1–R18 + Checkstyle/PMD/SpotBugs tạo thành bộ guard đầy đủ: kiến trúc, coding convention, format, bug pattern.
- Vi phạm bị chặn ngay tại CI — không trôi vào codebase; ADR-0101/0202 không bị xói mòn theo thời gian.
- Javadoc bắt buộc → doc tự động qua IDE và CI artifact.
- Onboarding nhanh hơn: dev mới biết ngay convention qua feedback CI.

**Tiêu cực / giới hạn:**
- ArchUnit chỉ kiểm **cấu trúc**, KHÔNG kiểm ngữ nghĩa logic — idempotency, business logic, thread-safety phải qua code review + test.
- Checkstyle `MissingJavadocMethod` gây friction nếu cấu hình nhầm scope — phải chắc scope=public.
- PMD CPD có thể false positive với MapStruct generated code → cần `pmd-exclusions.properties`.
- SpotBugs chậm build — tách job CI nếu cần.
- Số lượng rule nhiều → cần tuning ban đầu để loại false positive.

## Alternatives considered

- **Chỉ code review**: loại vì dễ bỏ sót khi team đông / dự án lớn.
- **Tách module Maven để ép dependency**: nặng hơn; ArchUnit đủ và linh hoạt hơn cho single-module.
- **Chỉ ArchUnit cho coding rules**: ArchUnit không đọc comment, format, complexity → mỗi công cụ làm đúng việc.
- **SonarQube thay PMD/SpotBugs**: mạnh hơn nhưng yêu cầu server riêng — on-premise, team nhỏ, PMD/SpotBugs đủ và chạy trong Maven pipeline.
