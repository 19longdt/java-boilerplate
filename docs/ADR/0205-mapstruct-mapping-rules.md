# ADR-0205: MapStruct mapping rules cho infrastructure adapter

- Status: Accepted
- Date: 2026-06-19
- Deciders: Technical Leader + team

## Context

Infrastructure adapter map giữa ba dạng object:

```
Command  ──toNewEntity──►  JpaEntity  ──toResult──►  DomainResult
                ◄──applyUpdate──┘
```

Một số field của `JpaEntity` **không thuộc source mapping hiện tại** — chúng là generated, immutable
sau create, hoặc được quản lý bởi hệ thống khác. Nếu không khai báo rõ ràng, MapStruct sẽ:
- Báo `unmapped target` (warning → error khi bật strict)
- Hoặc ghi đè field không được phép thay đổi (silent corruption)

Ngoài ra, `ignore = true` có thể bị hiểu nhầm là cơ chế **patch/partial-update** — dẫn đến logic sai
khi field bị null trong partial request nhưng entity giữ nguyên giá trị cũ.

## Decision

### 1. Mapper placement

Mapper hạ tầng đặt **cùng package** với adapter:

```
infrastructure/relational/{context}/adapter/
    *JpaMapper.java          ← MapStruct interface
    *RelationalRepository.java
```

Repository gọi mapper, không giữ logic transform inline.

---

### 2. Phân loại `ignore = true`

Mỗi `ignore = true` phải thuộc **một trong bốn nhóm** sau. Comment phân loại là bắt buộc khi không hiển nhiên:

| Nhóm | Mô tả | Ví dụ |
|------|-------|-------|
| `generated` | DB sinh ra, không map từ bất kỳ nguồn nào | `id` |
| `immutable` | Set một lần khi create, không được ghi đè | `creator`, `createTime` |
| `managed elsewhere` | Hệ thống ngoài quản lý, service này không chạm | `inventoryId`, `inventoryCount` |
| `out of scope` | Không thuộc use case này, để nguyên giá trị entity | field chỉ dùng ở flow khác |

```java
// ĐÚNG — mỗi ignore rõ nhóm
@Mapping(target = "id",             ignore = true)  // generated
@Mapping(target = "creator",        ignore = true)  // immutable
@Mapping(target = "createTime",     ignore = true)  // immutable
@Mapping(target = "inventoryId",    ignore = true)  // managed elsewhere
@Mapping(target = "inventoryCount", ignore = true)  // managed elsewhere
void applyUpdate(@MappingTarget ProductJpaEntity entity, UpdateProductCommand command, LocalDateTime now);
```

---

### 3. `ignore = true` KHÔNG phải patch semantics

`ignore = true` có nghĩa: **"field này không thuộc nguồn map, giữ nguyên giá trị entity"**. Điều đó
**không** có nghĩa: *"nếu command.field == null thì giữ nguyên"* — đây là patch semantics, phải xử
lý tường minh bằng method riêng.

```java
// SAI — dùng ignore = true để làm patch
@Mapping(target = "name", ignore = true)   // Ý định: "nếu null thì không update"
                                           // Thực tế: luôn bỏ qua name, kể cả khi có giá trị

// ĐÚNG — partial update cần cấu hình riêng
@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
void applyPatch(@MappingTarget ProductJpaEntity entity, PatchProductCommand command);
```

---

### 4. `@MappingTarget` cho full update

Full update (tất cả mutable field đều được ghi) dùng `@MappingTarget` — mutate entity đang được
JPA track, không tạo entity mới (tránh mất lazy-load context).

```java
void applyUpdate(@MappingTarget ProductJpaEntity entity, UpdateProductCommand command, LocalDateTime now);
```

---

### 5. `expression` cho derived field

Dùng `expression` cho **data transform thuần túy** — chuyển đổi kỹ thuật không mang quyết định
nghiệp vụ. Không đặt business rule vào mapper.

```java
// ĐÚNG — NFD normalization là kỹ thuật persistence/search, không phải business rule
@Mapping(target = "normalizedName", expression = "java(normalizeName(command.name()))")
ProductGroupJpaEntity toNewEntity(CreateGroupCommand command, LocalDateTime now);

default String normalizeName(String value) {
    return Normalizer.normalize(value, Normalizer.Form.NFD)
        .replaceAll("\\p{M}+", "")
        .trim()
        .toUpperCase(Locale.ROOT);
}

// SAI — business rule nhét vào mapper
@Mapping(target = "status", expression = "java(command.price().compareTo(THRESHOLD) > 0 ? PREMIUM : STANDARD)")
```

---

### 6. Timestamp — truyền vào, không gọi `now()` bên trong mapper

`LocalDateTime.now()` bên trong mapper làm test khó: không kiểm soát được giá trị. Truyền `now`
như tham số bình thường; caller (repository) gọi `LocalDateTime.now()` một lần.

```java
// ĐÚNG
ProductJpaEntity toNewEntity(CreateProductCommand command, LocalDateTime now);

// SAI
@Mapping(target = "createTime", expression = "java(java.time.LocalDateTime.now())")
```

## Consequences

**Tích cực:**
- Mapping rule explicit, reviewable — reviewer thấy ngay field nào bị protect và tại sao
- Repository mỏng hơn, không giữ logic transform inline
- Tách rõ full-update vs patch — không suy diễn sai
- Test timestamp dễ hơn vì `now` là tham số

**Tiêu cực / đánh đổi:**
- Call site phải truyền `now` — một tham số thêm so với mapper tự gọi `LocalDateTime.now()`
- Partial update cần method riêng — không tái dùng được full-update mapper

## Alternatives considered

**`@BeanMapping(unmappedTargetPolicy = IGNORE)` toàn bộ mapper**: bỏ qua unmapped warning cho tất
cả field. Bác bỏ vì mất đi lớp bảo vệ — field mới thêm vào entity không được map sẽ im lặng bị bỏ qua.

**Inline mapping trong repository (không dùng MapStruct)**: đơn giản hơn khi mapper nhỏ. Chấp nhận
được khi < 5 field; bắt buộc tách ra mapper khi ≥ 5 field hoặc có derived field.
