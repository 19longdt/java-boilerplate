# ADR-0006: Redis cache cho logic xử lý, key bắt buộc chứa tenant

- Status: Accepted
- Date: 2026-06-15
- Deciders: Technical Leader + team

## Context

Cần cache cho logic xử lý / đọc nóng để giảm tải DB. Service chạy nhiều instance → cache cục bộ thuần
không đủ nhất quán. Quan trọng: hệ thống multi-datasource định tuyến theo tenant (ADR-0002), nên cache
sai key sẽ gây rò rỉ dữ liệu giữa khách hàng.

## Decision

- Dùng **Spring Cache abstraction** với backend **Redis** (distributed), cho nhiều instance dùng chung.
  Caffeine có thể làm **L1 local** optional (two-tier), chọn qua `app.cache.type=redis|two-tier|none`.
- Cache đặt ở tầng **Service** (cross-cutting), không lẫn vào repository/persistence.
- **Cache key BẮT BUỘC chứa tenant/customer id** (vd `product:{tenantId}:{productId}`).
- Mọi cache có **TTL** + Redis `maxmemory-policy`; cấm cache vô hạn.
- **Evict/update cache SAU khi transaction commit** (qua `@TransactionalEventListener` / `TransactionSynchronization`),
  không evict giữa transaction.
- Kết nối Redis cài sẵn trên server (on-prem) qua config ngoài.

## Consequences

**Tích cực:**
- Giảm tải DB, nhất quán giữa các instance.
- Tenant trong key ngăn rò rỉ dữ liệu chéo khách hàng.

**Tiêu cực / rủi ro:**
- Quên tenant trong key = lỗ hổng nghiêm trọng → cần review kỹ + test cache isolation theo tenant.
- Cache + transaction sai thứ tự → đọc giá trị cũ; bắt buộc evict sau commit.

## Alternatives considered

- **Local cache (Caffeine) thuần**: loại vì không nhất quán giữa nhiều instance.
- **Không cache**: loại vì có đường đọc nóng cần giảm tải.
