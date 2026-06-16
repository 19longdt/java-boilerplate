# ADR-0009: Triển khai on-premise bằng fat JAR, không dùng Docker

- Status: Accepted
- Date: 2026-06-15
- Deciders: Technical Leader + team

## Context

Hệ thống triển khai trên **server on-premise**. Hạ tầng (MSSQL, PostgreSQL, Elasticsearch, Kafka, Redis,
Logstash, APM Server, Kibana) đã được cài đặt và vận hành trực tiếp trên server, không qua container.
Không có nhu cầu (và không dùng) Docker cho deployment.

## Decision

- Đóng gói service thành **executable fat JAR** (Spring Boot), chạy bằng **JRE 21** cài trên server.
- Thư mục `deploy/`: script khởi động (`start.sh`/`start.bat`) với JVM flags, mẫu **systemd unit** (Linux)
  hoặc Windows Service, và `application-prod.yml.example`.
- **Config tách ngoài** artifact: `application-{env}.yml` + env var; secret không nhúng vào JAR.
- App **kết nối tới hạ tầng cài sẵn trên server** qua config (host/port/credential), không nhúng cứng.
- **Không** tạo Dockerfile / docker-compose. CI đóng gói JAR artifact, **không build Docker image**.

## Consequences

**Tích cực:**
- Khớp môi trường vận hành thực tế; đơn giản hóa pipeline (không registry, không image).
- Cấu hình theo 12-factor (config ngoài) → một artifact chạy nhiều môi trường.

**Tiêu cực / rủi ro:**
- Không có cô lập môi trường kiểu container → phụ thuộc phiên bản JRE/OS trên server (cần chuẩn hóa runtime).
- Quản lý nhiều instance/scale thủ công hơn (systemd + load balancer thay vì orchestrator).

## Alternatives considered

- **Docker + docker-compose**: loại theo yêu cầu vận hành on-prem không dùng Docker.
- **Kubernetes**: ngoài phạm vi hiện tại.
