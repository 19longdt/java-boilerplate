# STEP-01: Maven Skeleton + Package Structure + ArchUnit R1–R17 + Static Analysis

## Mục tiêu

Tạo nền tảng kỹ thuật cho toàn bộ boilerplate:
- Maven project với đầy đủ dependencies và plugins
- Cấu trúc package phản ánh Clean Architecture có chọn lọc (ADR-0001)
- **17 ArchUnit test** cho R1–R17 chạy trong CI, fail build nếu vi phạm
- Config Checkstyle / PMD / SpotBugs + find-sec-bugs
- Exception hierarchy (`BaseException → NotFoundException / BadRequestException / ConflictException / UnprocessableEntityException / SystemException`) trong `domain/exception/`
- `application.yml` skeleton với 4-pool datasource placeholder

Output của bước này: `mvn verify` PASS trên codebase gần như rỗng (chỉ có skeleton).

---

## ADR ràng buộc

| ADR | Quyết định liên quan |
|-----|---------------------|
| ADR-0001 | Clean Architecture có chọn lọc — 5 package: presentation, application, domain, infrastructure, config |
| ADR-0002 | 4 HikariCP pool (placeholder trong application.yml) + LazyConnectionDataSourceProxy |
| ADR-0009 | On-premise fat JAR — `spring-boot-maven-plugin` + không có Docker |
| ADR-0011 | ArchUnit R1–R17 + Checkstyle + PMD + SpotBugs |

---

## Prerequisite

Không có — đây là bước đầu tiên.

---

## Files được tạo

```
java-boilerplate/
├── pom.xml                                          ← tất cả dependencies + plugins
├── checkstyle.xml                                   ← 11 Checkstyle rules
├── pmd.xml                                          ← PMD ruleset
├── pmd-exclusions.properties                        ← exclude MapStruct generated code
├── spotbugs-exclude.xml                             ← exclude generated/proxy classes
├── .gitignore
└── src/
    ├── main/
    │   ├── java/com/company/boilerplate/
    │   │   ├── JavaBoilerplateApplication.java      ← @SpringBootApplication
    │   │   ├── presentation/
    │   │   │   ├── package-info.java
    │   │   │   ├── web/
    │   │   │   │   ├── package-info.java
    │   │   │   │   └── dto/package-info.java
    │   │   │   ├── grpc/package-info.java
    │   │   │   └── messaging/
    │   │   │       ├── package-info.java
    │   │   │       └── dto/package-info.java
    │   │   ├── application/
    │   │   │   ├── package-info.java
    │   │   │   └── client/package-info.java         ← outbound HTTP clients (circuit breaker)
    │   │   ├── domain/
    │   │   │   ├── package-info.java
    │   │   │   └── exception/
    │   │   │       ├── BaseException.java           ← abstract, RuntimeException, no HttpStatus
    │   │   │       ├── NotFoundException.java       ← → 404
    │   │   │       ├── BadRequestException.java     ← → 400
    │   │   │       ├── ConflictException.java       ← → 409
    │   │   │       ├── UnprocessableEntityException.java  ← → 422
    │   │   │       └── SystemException.java         ← → 500
    │   │   ├── infrastructure/
    │   │   │   ├── package-info.java
    │   │   │   ├── relational/
    │   │   │   │   ├── package-info.java
    │   │   │   │   ├── entity/package-info.java
    │   │   │   │   └── routing/package-info.java
    │   │   │   └── search/
    │   │   │       ├── package-info.java
    │   │   │       └── document/package-info.java
    │   │   ├── common/
    │   │   │   └── package-info.java                ← utilities thuần Java (không có exception)
    │   │   └── config/package-info.java
    │   └── resources/
    │       ├── application.yml                      ← skeleton: 4 datasource pools, Kafka, Redis,
    │       ├── application-local.yml                   Resilience4j defaults, Actuator
    │       └── elasticapm.properties
    └── test/
        └── java/com/company/boilerplate/
            └── arch/
                └── ArchitectureRulesTest.java       ← R1–R17 (17+ @ArchTest methods)
```

---

## Chi tiết thực hiện

### pom.xml — dependencies chính

| Nhóm | Artifact |
|------|----------|
| Spring Boot | web, data-jpa, security, oauth2-resource-server, data-redis, cache, actuator, validation, aop |
| DB drivers | mssql-jdbc, postgresql (runtime) |
| Migration | liquibase-core |
| Messaging | spring-kafka |
| gRPC | net.devh:grpc-spring-boot-starter:3.1.0.RELEASE |
| Elasticsearch | co.elastic.clients:elasticsearch-java:8.14.0 |
| Resilience4j | resilience4j-spring-boot3 (via BOM), resilience4j-micrometer |
| Mapping | mapstruct:1.5.5.Final (+ mapstruct-processor, lombok-mapstruct-binding) |
| Observability | logstash-logback-encoder:7.4, apm-agent-attach:1.49.0, micrometer-registry-prometheus |
| API docs | springdoc-openapi-starter-webmvc-ui:2.5.0 |
| Cache L1 | caffeine |
| Test | spring-boot-starter-test, spring-security-test, spring-kafka-test |
| ArchUnit | archunit-junit5:1.3.0 |

### Plugins

| Plugin | Mục đích |
|--------|---------|
| `maven-compiler-plugin` | Java 21, annotation processors: MapStruct + Lombok (thứ tự đúng) |
| `spring-boot-maven-plugin` | Đóng gói fat JAR, exclude Lombok |
| `spotless-maven-plugin` | google-java-format, trim trailing whitespace, enforce import order |
| `maven-checkstyle-plugin` | checkstyle.xml, fail build trên violation |
| `maven-pmd-plugin` | pmd.xml, CPD (minimumTokens=100), exclude MapStruct generated |
| `spotbugs-maven-plugin` | spotbugs-exclude.xml, find-sec-bugs plugin |
| `jacoco-maven-plugin` | coverage gate ≥ 80% line / ≥ 70% branch trên package `application.*` |

### ArchUnit test — R1–R17

File: `src/test/java/com/company/boilerplate/arch/ArchitectureRulesTest.java`

`@AnalyzeClasses(packages = "com.company.boilerplate", importOptions = DoNotIncludeTests)`

| Rule | ArchUnit expression tóm tắt |
|------|----------------------------|
| R1 | `noClasses().that().resideInAnyPackage("..presentation.web..", "..presentation.grpc..", "..presentation.messaging..").should().accessClassesThat().resideInAnyPackage("..domain..", "..infrastructure..")` |
| R2 | `noClasses().that().resideInAPackage("..application..").should().dependOnClassesThat().resideInAPackage("..infrastructure..")` |
| R3 | `noClasses().that().resideInAPackage("..infrastructure..").should().dependOnClassesThat().resideInAPackage("..presentation..")` |
| R4 | `classes().that().resideInAPackage("..domain..").and().areInterfaces().should().haveSimpleNameEndingWith("Repository")` |
| R5 | `noClasses().that().haveSimpleNameEndingWith("RelationalRepository").should().resideOutsideOfPackage("..infrastructure.relational..")` |
| R6 | `noClasses().that().haveSimpleNameEndingWith("EsRepository").should().resideOutsideOfPackage("..infrastructure.search..")` |
| R7 | `noMethods().that().areDeclaredInClassesThat().resideInAPackage("..infrastructure.search..").and().haveNameMatching("(save\|delete\|insert\|update\|..)(.*)")` |
| R8 | `classes().that().haveSimpleNameEndingWith("Controller").should().resideInAPackage("..presentation.web..")` (+ GrpcService, Consumer) |
| R9 | `noClasses/noMethods().that().resideOutsideOfPackages("..application..", "..config..").should().beAnnotatedWith(Transactional.class)` |
| R10 | `noFields().should().beAnnotatedWith(Autowired.class)` |
| R11 | `fields().that().haveRawType("org.slf4j.Logger").should().bePrivate().andShould().beStatic().andShould().beFinal()` |
| R12 | `fields().that().areDeclaredInClassesThat().areAnnotatedWith(Service.class).should().beFinal()` |
| R13 | `classes().that().resideInAPackage("..application..command..")` + `..application..result..` + named types → `.should().beRecords()` |
| R14 | `classes().that().haveSimpleNameEndingWith("Exception").and().doNotHaveSimpleName("BaseException").should().beAssignableTo(BaseException.class)` |
| R15 | `NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS` (GeneralCodingRules) |
| R16 | `NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING` + `NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS` |
| R17 | Custom `ArchCondition`: `@Service` có > 10 public method → build fail (xem ADR-0013) |

### Exception hierarchy

```
BaseException (abstract, RuntimeException)      ← domain/exception/
  ├── errorCode: String                          ← không có httpStatus — mapping ở GlobalExceptionHandler
  ├── NotFoundException        → HTTP 404
  ├── BadRequestException      → HTTP 400
  ├── ConflictException        → HTTP 409
  ├── UnprocessableEntityException → HTTP 422
  └── SystemException          → HTTP 500 (include root cause, không expose detail)
```

`GlobalExceptionHandler` trong `presentation/web/` map exception type → HTTP status.

---

## Coding Rules Checklist

| Rule | Kiểm tra |
|------|---------|
| R10 | ✅ Exception classes dùng constructor, không @Autowired |
| R11 | N/A — chưa có Logger ở STEP-01 |
| R12 | N/A — chưa có @Service bean |
| R13 | N/A — chưa có Command/Result |
| R14 | ✅ NotFoundException, BadRequestException, ... extend BaseException |
| R15 | ✅ Không System.out/err trong bất kỳ file nào |
| R16 | ✅ Không throw Exception/RuntimeException raw |
| Checkstyle | ✅ Javadoc đầy đủ cho class public |

---

## Acceptance Criteria (Verify)

1. `mvn compile` → BUILD SUCCESS (không lỗi compile).
2. `mvn test` → ArchUnit test **PASS** trên codebase skeleton (không có violation với package rỗng).
3. `mvn verify` → BUILD SUCCESS (Checkstyle / PMD / SpotBugs không báo lỗi HIGH trên skeleton).
4. File `target/*.jar` được tạo bởi `spring-boot-maven-plugin` (fat JAR executable).
5. 5 package chính tồn tại: `presentation`, `application`, `domain`, `infrastructure`, `config`.
6. `ArchitectureRulesTest.java` có đúng 17+ `@ArchTest` fields, cover R1–R17.
7. `domain/exception/` có `BaseException` (abstract) + 5 subclass, không import `HttpStatus`.
8. Không có dependency `docker`, `testcontainers` trong `pom.xml`.
9. `checkstyle.xml` / `pmd.xml` / `spotbugs-exclude.xml` tồn tại ở root.

---

## Ghi chú thực hiện (đã hoàn thành)

- Spring Boot `3.3.5`, Java `21`
- Elasticsearch client `8.14.0` (update lên 9.x khi ES server upgrade)
- `LazyConnectionDataSourceProxy` placeholder trong `application.yml` comment — implement trong STEP-04
- `spotless-maven-plugin` chạy `check` ở phase `verify`; dev chạy `mvn spotless:apply` để auto-format
- `jacoco` coverage gate áp dụng cho package `application.*`
- R17 dùng custom `ArchCondition` với `JavaModifier.PUBLIC` (không dùng `java.lang.reflect.Modifier`)
