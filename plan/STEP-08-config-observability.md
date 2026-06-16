# STEP-08: Config + Observability — Profiles + Security + Logstash + Elastic APM + Deploy

## Mục tiêu

Hoàn thiện lớp cấu hình và observability:
- Multi-profile config (`local`, `dev`, `prod`) với externalized secrets
- Spring Security resource server JWT (disable được cho local)
- **Structured JSON logging** → Logstash qua TCP (self-attach, không `-javaagent`)
- **Elastic APM self-attach** khi bootstrap (không cần flag JVM ngoài)
- JPA Auditing (`AuditorAware`) — điền `createdBy`/`updatedBy` tự động
- On-premise deploy artifacts: `deploy/start.sh`, `deploy/start.bat`, `deploy/app.service`

---

## ADR ràng buộc

| ADR | Quyết định liên quan |
|-----|---------------------|
| ADR-0008 | LOG → Logstash (`logstash-logback-encoder`); TRACE → Elastic APM (`apm-agent-attach` self-attach); pluggable cho OTel sau; log JSON luôn bật |
| ADR-0009 | On-premise fat JAR; không Docker; `deploy/` gồm start script + systemd unit |
| ADR-0011 | R10 (constructor injection trong config beans) |

---

## Prerequisite

- STEP-01 (`logstash-logback-encoder`, `apm-agent-attach` đã có trong pom.xml)
- STEP-04 (entity classes để JPA Auditing hoạt động)

---

## Files cần tạo / sửa

```
src/main/java/com/company/boilerplate/config/
├── ObservabilityConfig.java            ← ElasticApmAttacher.attach() khi startup
├── SecurityConfig.java                 ← Spring Security JWT resource server
├── JpaAuditingConfig.java              ← @EnableJpaAuditing, AuditorAware bean
└── AsyncConfig.java                    ← @EnableAsync, TaskExecutor beans (I/O + CPU)

src/main/resources/
├── logback-spring.xml                  ← LogstashEncoder + TCP appender + console fallback
├── elasticapm.properties               ← SỬA: đầy đủ config keys
├── application-dev.yml
└── application-prod.yml.example        ← KHÔNG commit secret, chỉ là mẫu

deploy/
├── start.sh                            ← Linux: java -jar với JVM flags
├── start.bat                           ← Windows: java -jar
└── app.service                         ← systemd unit file mẫu
```

---

## Chi tiết thực hiện

### ObservabilityConfig

```java
@Configuration
public class ObservabilityConfig {

    // Gọi ngay khi bean được tạo — tự attach APM agent, không cần -javaagent
    @PostConstruct
    public void attachApmAgent() {
        ElasticApmAttacher.attach();
    }
}
```

Elastic APM tự bơm `traceId`, `spanId` vào MDC → xuất hiện trong log JSON.

### logback-spring.xml

```xml
<springProfile name="local">
    <!-- Console JSON — local dev -->
    <appender name="CONSOLE" class="ch.qos.logback.core.ConsoleAppender">
        <encoder class="net.logstash.logback.encoder.LogstashEncoder"/>
    </appender>
</springProfile>

<springProfile name="dev,prod">
    <!-- TCP → Logstash -->
    <appender name="LOGSTASH" class="net.logstash.logback.appender.LogstashTcpSocketAppender">
        <destination>${LOGSTASH_HOST:localhost}:${LOGSTASH_PORT:5000}</destination>
        <encoder class="net.logstash.logback.encoder.LoggingEventCompositeJsonEncoder">
            <providers>
                <timestamp/>
                <logLevel/>
                <loggerName/>
                <message/>
                <mdc/>                      <!-- chứa traceId, spanId, tenant -->
                <arguments/>
                <stackTrace/>
                <pattern>
                    <pattern>{"service": "${spring.application.name:-boilerplate}", "env": "${APP_ENV:-local}"}</pattern>
                </pattern>
            </providers>
        </encoder>
    </appender>
    <!-- Fallback console nếu Logstash không kết nối được -->
    <appender name="CONSOLE" class="ch.qos.logback.core.ConsoleAppender">
        <encoder class="net.logstash.logback.encoder.LogstashEncoder"/>
    </appender>
</springProfile>
```

**Bắt buộc fields trong mọi log record:** `traceId`, `spanId`, `service`, `tenant`, `level`, `timestamp` (ADR-0008).

### SecurityConfig

```java
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    @ConditionalOnProperty(name = "app.security.enabled", havingValue = "true", matchIfMissing = true)
    public SecurityFilterChain securedFilterChain(HttpSecurity http) throws Exception {
        return http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                .anyRequest().authenticated())
            .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .build();
    }

    // Permit-all cho local dev khi security disabled
    @Bean
    @ConditionalOnProperty(name = "app.security.enabled", havingValue = "false")
    public SecurityFilterChain openFilterChain(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
            .csrf(AbstractHttpConfigurer::disable)
            .build();
    }
}
```

### JpaAuditingConfig + AuditorAware

```java
@Configuration
@EnableJpaAuditing(auditorAwareRef = "currentUserAuditor")
public class JpaAuditingConfig {

    @Bean
    public AuditorAware<String> currentUserAuditor() {
        // Đọc từ SecurityContext (JWT sub) hoặc MDC "userId"
        return () -> Optional.ofNullable(SecurityContextHolder.getContext().getAuthentication())
            .map(Authentication::getName);
    }
}
```

Entity `@CreatedBy`, `@LastModifiedBy`, `@CreatedDate`, `@LastModifiedDate` tự điền.

### AsyncConfig

```java
@Configuration
@EnableAsync
public class AsyncConfig {

    // I/O-bound pool — cho external API calls, email, v.v.
    @Bean("ioTaskExecutor")
    public TaskExecutor ioTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(10);
        executor.setMaxPoolSize(50);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("io-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }

    // CPU-bound pool
    @Bean("cpuTaskExecutor")
    public TaskExecutor cpuTaskExecutor() {
        int cores = Runtime.getRuntime().availableProcessors();
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(cores + 1);
        executor.setMaxPoolSize(cores + 1);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("cpu-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }
}
```

Virtual Threads (Java 21): thêm `spring.threads.virtual.enabled=true` trong `application.yml` để Spring MVC và `@Async` dùng virtual thread executor.

### deploy/ artifacts

**`deploy/start.sh`**:
```bash
#!/bin/bash
APP_JAR="java-boilerplate-1.0.0-SNAPSHOT.jar"
JAVA_OPTS="-XX:+UseG1GC -XX:MaxRAMPercentage=75.0 -XX:MaxGCPauseMillis=200
           -XX:StartFlightRecording=filename=app.jfr,maxsize=100m
           -Xlog:gc*:file=gc.log:time,uptime"
SPRING_OPTS="--spring.profiles.active=prod --spring.config.location=file:./application-prod.yml"
java $JAVA_OPTS -jar $APP_JAR $SPRING_OPTS
```

**`deploy/app.service`** (systemd):
```ini
[Unit]
Description=Java Boilerplate Service
After=network.target

[Service]
User=appuser
WorkingDirectory=/opt/java-boilerplate
ExecStart=/usr/bin/java -XX:MaxRAMPercentage=75.0 -jar java-boilerplate.jar --spring.profiles.active=prod
Restart=on-failure
RestartSec=10

[Install]
WantedBy=multi-user.target
```

---

## Coding Rules Checklist

| Rule | Kiểm tra |
|------|---------|
| R10 | Config beans dùng constructor injection (không `@Autowired` field) |
| R11 | Logger `private static final` trong `ObservabilityConfig` |
| ADR-0008 | Không commit hard-coded Logstash host/APM URL — dùng env var |
| ADR-0009 | Không có Docker file/compose trong deliverable |

---

## Acceptance Criteria (Verify)

1. `mvn package` tạo fat JAR executable (`target/*.jar`).
2. `java -jar target/*.jar --spring.profiles.active=local` starts mà không lỗi (localhost infra không cần có).
3. Log output là JSON (LogstashEncoder) — không plain text.
4. `ElasticApmAttacher.attach()` được gọi trong `ObservabilityConfig.@PostConstruct`.
5. `/actuator/health` trả `UP` với liveness/readiness probes.
6. `deploy/start.sh`, `deploy/start.bat`, `deploy/app.service` tồn tại trong thư mục `deploy/`.
7. Không có secret/password trong bất kỳ file `application-*.yml` nào (chỉ env var placeholder `${VAR}`).
8. `AuditingEntityListener` hoạt động: create entity → `createdBy` và `createdAt` được điền tự động.
