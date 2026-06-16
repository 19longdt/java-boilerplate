# ADR-0008: Observability mặc định Logstash + Elastic APM, OTel phát triển sau

- Status: Accepted
- Date: 2026-06-15
- Deciders: Technical Leader + team

## Context

Cần logging + distributed tracing/APM cho hệ thống. Hạ tầng team đang theo hướng Elastic stack
(Elasticsearch, Kibana, APM Server, Logstash) cài trên server on-prem. Muốn mặc định dùng đúng các dependency
quen thuộc, nhưng vẫn để ngỏ khả năng đổi backend (OpenTelemetry) về sau.

## Decision

**Mặc định — implement sẵn:**
- **Logging → Logstash**: dependency `net.logstash.logback:logstash-logback-encoder`; `logback-spring.xml`
  với JSON encoder + `LogstashTcpSocketAppender` (fallback console-json cho local). Field bắt buộc:
  `traceId`, `spanId`, `service`, `tenant`, `level`, `timestamp`.
- **Trace/APM → Elastic APM**: dependency `co.elastic.apm:apm-agent-attach`; gọi `ElasticApmAttacher.attach()`
  lúc bootstrap (**self-attach**, không cần `-javaagent` ngoài lệnh chạy). Cấu hình qua `elasticapm.properties`/env.

**Pluggable — phát triển sau (chỉ chừa interface/cấu trúc, chưa implement):**
- Trừu tượng để thêm **OpenTelemetry → otel-collector** mà không sửa code nghiệp vụ.
- Code app dùng SLF4J trung lập; trace context theo chuẩn **W3C `traceparent`** để tương thích về sau.

**Ràng buộc:**
- Hai trục độc lập: LOG (logback appender) vs TRACE/APM.
- KHÔNG chạy đồng thời Elastic APM agent + OTel agent (xung đột instrumentation) — chọn 1.
- Log JSON luôn bật; đổi appender đích không đổi format/field `traceId`.

## Consequences

**Tích cực:**
- Khớp ngay hạ tầng Elastic stack on-prem; dùng dependency quen thuộc.
- Self-attach gọn, không cần sửa lệnh chạy JVM với `-javaagent`.

**Tiêu cực / rủi ro:**
- Self-attach attach sau khi JVM start → một số instrumentation rất sớm có thể kém đầy đủ hơn `-javaagent`
  (chấp nhận được với Spring Boot thường; chuyển `-javaagent` nếu cần độ phủ tối đa).
- Mới chỉ có một backend thực thi → khi cần OTel phải làm thêm (đã chừa interface + W3C traceparent).

## Alternatives considered

- **OpenTelemetry làm mặc định**: hoãn — ưu tiên khớp hạ tầng Elastic hiện có, OTel làm sau.
- **`-javaagent` cho Elastic APM**: vẫn hỗ trợ được, nhưng mặc định chọn self-attach cho gọn deploy.
