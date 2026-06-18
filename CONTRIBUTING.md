# Contributing Guide

---

## Definition of Done

PR chỉ được merge khi đáp ứng **tất cả** 10 tiêu chí:

- [ ] **Build pass**: `mvn verify` thành công — compile, unit test, Checkstyle, Spotless, SpotBugs, PMD
- [ ] **ArchUnit pass**: R1–R17 không vi phạm (chạy cùng `mvn test`)
- [ ] **Coverage**: JaCoCo coverage ≥ 80% cho code mới (`mvn verify` hiển thị trong report)
- [ ] **Javadoc**: mọi class và method `public` có Javadoc — `@param`, `@return`, `@throws` khớp chữ ký
- [ ] **No magic number**: không có literal số/string, đã extract thành constant hoặc enum
- [ ] **Naming**: tên class/method/variable từ ubiquitous language, không dùng `Manager`, `Processor`, `Helper`
- [ ] **Architecture boundary**: `presentation.*` không import `infrastructure.*`; `@Transactional` chỉ ở `application`
- [ ] **Error handling**: dùng đúng exception subclass (`NotFoundException`, `BadRequestException`, v.v.); không `catch (Exception e)` chung; không return `null`
- [ ] **Logging**: SLF4J `{}` placeholder; không log sensitive data; logger `private static final`
- [ ] **Test**: mọi case nghiệp vụ quan trọng có unit test; integration test (nếu có) chạy SKIP khi thiếu infra

---

## PR Template

```
## Summary
- <mô tả ngắn gọn thay đổi>
- <lý do / ticket liên quan>

## Changes
- [ ] Domain model / repository interface
- [ ] Application service
- [ ] Infrastructure impl
- [ ] Presentation (Controller / GrpcService / Consumer)
- [ ] DB migration (Liquibase)
- [ ] Config
- [ ] Test

## Test plan
- [ ] `mvn verify` PASS
- [ ] Các test case đã kiểm tra manually: ...
- [ ] Edge case: ...

## Definition of Done
- [ ] Build pass
- [ ] ArchUnit pass
- [ ] Coverage ≥ 80%
- [ ] Javadoc đầy đủ cho public API
- [ ] No magic number
- [ ] Naming từ ubiquitous language
- [ ] Architecture boundary giữ đúng
- [ ] Error handling dùng đúng exception hierarchy
- [ ] Logging dùng placeholder, không log sensitive
- [ ] Test case nghiệp vụ quan trọng có unit test
```

---

## Commit convention

Format: `<type>(<scope>): <subject>`

| Type | Khi nào |
|------|---------|
| `feat` | Tính năng mới |
| `fix` | Sửa bug |
| `refactor` | Refactor không thêm feature, không sửa bug |
| `docs` | Chỉ sửa tài liệu |
| `test` | Thêm/sửa test |
| `chore` | Config, build, dependency, không ảnh hưởng code logic |
| `perf` | Cải thiện performance |

Ví dụ:

```
feat(catalog): add product clone API with relationship copy
fix(routing): fix readOnly flag not propagated when LazyProxy wraps routing datasource
refactor(pricing): split ProductPricingService → ProductApprovalService (SRP)
test(circuit-breaker): add CircuitBreakerIT to verify OPEN state after 10 failures
chore(deps): upgrade resilience4j to 2.2.0
```

---

## Code review checklist

Reviewer check theo thứ tự ưu tiên:

**Kiến trúc (deal-breaker — không merge nếu vi phạm):**
- [ ] Dependency Rule: `presentation` không import `infrastructure` trực tiếp
- [ ] `@Transactional` không xuất hiện ở `presentation` hoặc `infrastructure`
- [ ] JPA Entity không lọt ra ngoài `infrastructure/`
- [ ] Command/Result/Event là `record`

**Naming & Structure:**
- [ ] Tên tiết lộ ý định; dùng ubiquitous language (tên domain thực tế)
- [ ] Method ≤ 30 dòng; làm đúng một việc; abstraction level đồng nhất
- [ ] Không tham số > 3; quá 3 thì dùng Command/Query record

**Error & Logging:**
- [ ] Dùng exception subclass phù hợp (`NotFoundException` thay vì `RuntimeException`)
- [ ] Không nuốt exception; không return `null`
- [ ] Log dùng `{}` placeholder; không log password/token
- [ ] Logger `private static final`

**Performance & Safety:**
- [ ] `@Service` fields là `final`; không mutable shared state
- [ ] `TenantContext.clear()` trong `afterCompletion`/`finally`
- [ ] List API có pagination
- [ ] Cache key chứa `tenantId`; có TTL

---

## Thêm ADR mới

Khi có quyết định kiến trúc mới ảnh hưởng toàn project:

1. Tạo file `docs/ADR/XXXX-ten-quyet-dinh.md` (Nygard format: Context → Decision → Consequences → Alternatives)
2. Thêm dòng vào `docs/ADR/README.md`
3. Cập nhật `docs/ARCHITECTURE.md` nếu ảnh hưởng đến tổng quan
4. Ghi rõ ngày và deciders

---

## Tài liệu liên quan

| Tài liệu | Nội dung |
|----------|---------|
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Clean Architecture + package structure + ADR index |
| [docs/CODING_RULES.md](docs/CODING_RULES.md) | 14 coding rules + Checkstyle/PMD/SpotBugs/ArchUnit |
| [docs/ADR/README.md](docs/ADR/README.md) | Danh sách ADR 0001–0014 |
