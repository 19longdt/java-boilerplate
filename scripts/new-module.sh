#!/bin/bash
# Clone skeleton từ module Product → NewModule.
#
# Usage:
#   ./scripts/new-module.sh Order order
#   ./scripts/new-module.sh Invoice invoice
#
# Tham số:
#   $1  MODULE_NAME   — PascalCase, ví dụ: Order
#   $2  MODULE_LOWER  — lowercase, ví dụ: order

set -euo pipefail

MODULE_NAME="${1:-}"
MODULE_LOWER="${2:-}"

if [[ -z "$MODULE_NAME" || -z "$MODULE_LOWER" ]]; then
  echo "Usage: $0 <ModuleName> <modulelower>"
  echo "  Example: $0 Order order"
  exit 1
fi

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
BASE_PKG="src/main/java/com/company/boilerplate"
TEST_PKG="src/test/java/com/company/boilerplate"
SRC="$ROOT_DIR/$BASE_PKG"
TST="$ROOT_DIR/$TEST_PKG"

echo "Creating module: $MODULE_NAME ($MODULE_LOWER)"

# ──────────────────────────────────────────────────
# Helper: copy a file, replacing Product→MODULE_NAME and product→MODULE_LOWER in content+filename
# ──────────────────────────────────────────────────
copy_and_rename() {
  local src_file="$1"
  local src_dir="$2"
  local dst_dir="$3"

  local filename
  filename="$(basename "$src_file")"
  local new_filename="${filename/Product/$MODULE_NAME}"

  mkdir -p "$dst_dir"
  sed \
    -e "s/Product/$MODULE_NAME/g" \
    -e "s/product/$MODULE_LOWER/g" \
    -e "s/catalog/$MODULE_LOWER/g" \
    "$src_file" > "$dst_dir/$new_filename"
  echo "  created: $dst_dir/$new_filename"
}

# ──────────────────────────────────────────────────
# 1. Domain model — enums / sealed interfaces
# ──────────────────────────────────────────────────
DST_MODEL="$SRC/domain/$MODULE_LOWER/model"
mkdir -p "$DST_MODEL"

cat > "$DST_MODEL/${MODULE_NAME}Status.java" << EOF
package com.company.boilerplate.domain.${MODULE_LOWER}.model;

/**
 * Lifecycle states for ${MODULE_NAME}.
 *
 * <p>Extend with additional states as the domain evolves.
 */
public enum ${MODULE_NAME}Status {
  /** Initial state — created but not yet active. */
  DRAFT,
  /** Live and available. */
  ACTIVE,
  /** No longer available. */
  INACTIVE
}
EOF
echo "  created: $DST_MODEL/${MODULE_NAME}Status.java"

# ──────────────────────────────────────────────────
# 2. Domain repository interface
# ──────────────────────────────────────────────────
DST_REPO="$SRC/domain/$MODULE_LOWER/repository"
mkdir -p "$DST_REPO"

cat > "$DST_REPO/${MODULE_NAME}Repository.java" << EOF
package com.company.boilerplate.domain.${MODULE_LOWER}.repository;

import java.util.Optional;

import com.company.boilerplate.application.${MODULE_LOWER}.command.Create${MODULE_NAME}Command;
import com.company.boilerplate.application.${MODULE_LOWER}.result.${MODULE_NAME}Result;

/**
 * Persistence contract for ${MODULE_NAME} — write path via RDBMS (ADR-0002, ADR-0003).
 *
 * <p>Implementation routing is decided at the infrastructure layer based on tenant and transaction
 * read-only flag; callers never reference implementation classes directly.
 */
public interface ${MODULE_NAME}Repository {

  /**
   * Persists a new ${MODULE_LOWER} record and returns the created result.
   *
   * @param cmd create command
   * @return persisted ${MODULE_LOWER} result
   */
  ${MODULE_NAME}Result save(Create${MODULE_NAME}Command cmd);

  /**
   * Finds a ${MODULE_LOWER} by its identifier within the given company.
   *
   * @param comId company identifier
   * @param id    ${MODULE_LOWER} identifier
   * @return result wrapped in Optional; empty if not found
   */
  Optional<${MODULE_NAME}Result> findById(int comId, int id);

  /**
   * Checks whether a ${MODULE_LOWER} with the given code already exists.
   *
   * @param comId company identifier
   * @param code  ${MODULE_LOWER} code
   * @return {@code true} if the code is already taken
   */
  boolean existsByCode(int comId, String code);
}
EOF
echo "  created: $DST_REPO/${MODULE_NAME}Repository.java"

# ──────────────────────────────────────────────────
# 3. Application command / result / query records
# ──────────────────────────────────────────────────
DST_CMD="$SRC/application/$MODULE_LOWER/command"
DST_RESULT="$SRC/application/$MODULE_LOWER/result"
DST_QUERY="$SRC/application/$MODULE_LOWER/query"
mkdir -p "$DST_CMD" "$DST_RESULT" "$DST_QUERY"

cat > "$DST_CMD/Create${MODULE_NAME}Command.java" << EOF
package com.company.boilerplate.application.${MODULE_LOWER}.command;

/**
 * Command to create a new ${MODULE_NAME}.
 *
 * @param comId company identifier
 * @param code  unique ${MODULE_LOWER} code within the company
 * @param name  display name
 */
public record Create${MODULE_NAME}Command(int comId, String code, String name) {}
EOF
echo "  created: $DST_CMD/Create${MODULE_NAME}Command.java"

cat > "$DST_RESULT/${MODULE_NAME}Result.java" << EOF
package com.company.boilerplate.application.${MODULE_LOWER}.result;

import com.company.boilerplate.domain.${MODULE_LOWER}.model.${MODULE_NAME}Status;

/**
 * Read projection returned by the ${MODULE_NAME} application service.
 *
 * @param id     identifier
 * @param comId  company identifier
 * @param code   unique code
 * @param name   display name
 * @param status current status
 */
public record ${MODULE_NAME}Result(
    int id, int comId, String code, String name, ${MODULE_NAME}Status status) {}
EOF
echo "  created: $DST_RESULT/${MODULE_NAME}Result.java"

cat > "$DST_QUERY/${MODULE_NAME}Query.java" << EOF
package com.company.boilerplate.application.${MODULE_LOWER}.query;

/**
 * Query parameters for listing ${MODULE_NAME}s.
 *
 * @param comId    company identifier
 * @param keyword  optional search keyword
 * @param page     zero-based page index
 * @param size     page size; must be positive
 */
public record ${MODULE_NAME}Query(int comId, String keyword, int page, int size) {}
EOF
echo "  created: $DST_QUERY/${MODULE_NAME}Query.java"

# ──────────────────────────────────────────────────
# 4. Application service
# ──────────────────────────────────────────────────
DST_SVC="$SRC/application/$MODULE_LOWER"

cat > "$DST_SVC/${MODULE_NAME}Service.java" << EOF
package com.company.boilerplate.application.${MODULE_LOWER};

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.company.boilerplate.application.${MODULE_LOWER}.command.Create${MODULE_NAME}Command;
import com.company.boilerplate.application.${MODULE_LOWER}.result.${MODULE_NAME}Result;
import com.company.boilerplate.domain.${MODULE_LOWER}.repository.${MODULE_NAME}Repository;
import com.company.boilerplate.domain.exception.ConflictException;
import com.company.boilerplate.domain.exception.NotFoundException;

/**
 * Business logic for ${MODULE_NAME} lifecycle — create, read, deactivate.
 *
 * <p>Stateless and thread-safe; called concurrently from REST, gRPC, and Kafka consumer.
 * Owns the {@code @Transactional} boundary for write operations (ADR-0001).
 */
@Service
public class ${MODULE_NAME}Service {

  private final ${MODULE_NAME}Repository ${MODULE_LOWER}Repository;

  /**
   * Constructs the service with its required repository.
   *
   * @param ${MODULE_LOWER}Repository persistence contract for ${MODULE_NAME}
   */
  public ${MODULE_NAME}Service(${MODULE_NAME}Repository ${MODULE_LOWER}Repository) {
    this.${MODULE_LOWER}Repository = ${MODULE_LOWER}Repository;
  }

  /**
   * Creates a new ${MODULE_NAME} for the given company.
   *
   * @param cmd create command; code must be unique within the company
   * @return persisted result
   * @throws ConflictException if the code already exists in this company
   */
  @Transactional
  public ${MODULE_NAME}Result create(Create${MODULE_NAME}Command cmd) {
    if (${MODULE_LOWER}Repository.existsByCode(cmd.comId(), cmd.code())) {
      throw new ConflictException(
          "${MODULE_NAME^^}_CODE_CONFLICT", "Code '" + cmd.code() + "' already exists");
    }
    return ${MODULE_LOWER}Repository.save(cmd);
  }

  /**
   * Returns a ${MODULE_NAME} by id.
   *
   * @param comId company identifier
   * @param id    ${MODULE_LOWER} identifier
   * @return result
   * @throws NotFoundException if the ${MODULE_LOWER} does not exist in this company
   */
  @Transactional(readOnly = true)
  public ${MODULE_NAME}Result getById(int comId, int id) {
    return ${MODULE_LOWER}Repository
        .findById(comId, id)
        .orElseThrow(
            () ->
                new NotFoundException(
                    "${MODULE_NAME^^}_NOT_FOUND", "${MODULE_NAME} id=" + id + " not found"));
  }
}
EOF
echo "  created: $DST_SVC/${MODULE_NAME}Service.java"

# ──────────────────────────────────────────────────
# 5. Infrastructure — JPA entity + relational repository
# ──────────────────────────────────────────────────
DST_ENTITY="$SRC/infrastructure/relational/entity"
DST_IMPL="$SRC/infrastructure/relational/impl"
mkdir -p "$DST_IMPL"

cat > "$DST_ENTITY/${MODULE_NAME}JpaEntity.java" << EOF
package com.company.boilerplate.infrastructure.relational.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.company.boilerplate.domain.${MODULE_LOWER}.model.${MODULE_NAME}Status;

/**
 * JPA entity for the {@code ${MODULE_LOWER}} table.
 *
 * <p>Must not leave the {@code infrastructure/relational} boundary (ADR-0001, ArchUnit).
 */
@Entity
@Table(name = "${MODULE_LOWER}")
public class ${MODULE_NAME}JpaEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private int id;

  @Column(name = "com_id", nullable = false)
  private int comId;

  @Column(name = "code", nullable = false, length = 50)
  private String code;

  @Column(name = "name", nullable = false, length = 255)
  private String name;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 20)
  private ${MODULE_NAME}Status status;

  /** Default constructor for JPA. */
  protected ${MODULE_NAME}JpaEntity() {}

  /**
   * Full constructor.
   *
   * @param comId  company identifier
   * @param code   unique code
   * @param name   display name
   * @param status initial status
   */
  public ${MODULE_NAME}JpaEntity(int comId, String code, String name, ${MODULE_NAME}Status status) {
    this.comId = comId;
    this.code = code;
    this.name = name;
    this.status = status;
  }

  /** @return entity identifier */
  public int getId() {
    return id;
  }

  /** @return company identifier */
  public int getComId() {
    return comId;
  }

  /** @return unique code */
  public String getCode() {
    return code;
  }

  /** @return display name */
  public String getName() {
    return name;
  }

  /** @return current status */
  public ${MODULE_NAME}Status getStatus() {
    return status;
  }
}
EOF
echo "  created: $DST_ENTITY/${MODULE_NAME}JpaEntity.java"

cat > "$DST_IMPL/${MODULE_NAME}RelationalRepository.java" << EOF
package com.company.boilerplate.infrastructure.relational.impl;

import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.company.boilerplate.application.${MODULE_LOWER}.command.Create${MODULE_NAME}Command;
import com.company.boilerplate.application.${MODULE_LOWER}.result.${MODULE_NAME}Result;
import com.company.boilerplate.domain.${MODULE_LOWER}.model.${MODULE_NAME}Status;
import com.company.boilerplate.domain.${MODULE_LOWER}.repository.${MODULE_NAME}Repository;
import com.company.boilerplate.infrastructure.relational.entity.${MODULE_NAME}JpaEntity;

/**
 * RDBMS implementation of {@link ${MODULE_NAME}Repository}.
 *
 * <p>Tenant-aware routing is handled by {@code TenantReadWriteRoutingDataSource}; this class only
 * converts between JPA entities and application records (ADR-0001, ADR-0002).
 */
@Repository
public class ${MODULE_NAME}RelationalRepository implements ${MODULE_NAME}Repository {

  private final ${MODULE_NAME}JpaRepositoryInternal jpaRepository;

  /**
   * Constructs the repository with the internal Spring Data JPA delegate.
   *
   * @param jpaRepository Spring Data JPA interface
   */
  public ${MODULE_NAME}RelationalRepository(${MODULE_NAME}JpaRepositoryInternal jpaRepository) {
    this.jpaRepository = jpaRepository;
  }

  @Override
  public ${MODULE_NAME}Result save(Create${MODULE_NAME}Command cmd) {
    ${MODULE_NAME}JpaEntity entity =
        new ${MODULE_NAME}JpaEntity(cmd.comId(), cmd.code(), cmd.name(), ${MODULE_NAME}Status.DRAFT);
    ${MODULE_NAME}JpaEntity saved = jpaRepository.save(entity);
    return toResult(saved);
  }

  @Override
  public Optional<${MODULE_NAME}Result> findById(int comId, int id) {
    return jpaRepository.findByComIdAndId(comId, id).map(this::toResult);
  }

  @Override
  public boolean existsByCode(int comId, String code) {
    return jpaRepository.existsByComIdAndCode(comId, code);
  }

  private ${MODULE_NAME}Result toResult(${MODULE_NAME}JpaEntity e) {
    return new ${MODULE_NAME}Result(e.getId(), e.getComId(), e.getCode(), e.getName(), e.getStatus());
  }
}
EOF
echo "  created: $DST_IMPL/${MODULE_NAME}RelationalRepository.java"

# Internal Spring Data JPA interface
DST_JPA="$SRC/infrastructure/relational/jpa"
mkdir -p "$DST_JPA"

cat > "$DST_JPA/${MODULE_NAME}JpaRepositoryInternal.java" << EOF
package com.company.boilerplate.infrastructure.relational.jpa;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.company.boilerplate.infrastructure.relational.entity.${MODULE_NAME}JpaEntity;

/**
 * Internal Spring Data JPA repository for {@code ${MODULE_NAME}JpaEntity}.
 *
 * <p>Used only by {@code ${MODULE_NAME}RelationalRepository}; must not be referenced outside
 * {@code infrastructure.relational}.
 */
public interface ${MODULE_NAME}JpaRepositoryInternal
    extends JpaRepository<${MODULE_NAME}JpaEntity, Integer> {

  /**
   * Finds a ${MODULE_NAME} by company and id.
   *
   * @param comId company identifier
   * @param id    ${MODULE_NAME} identifier
   * @return entity wrapped in Optional
   */
  Optional<${MODULE_NAME}JpaEntity> findByComIdAndId(int comId, int id);

  /**
   * Checks whether a ${MODULE_NAME} with the given code exists.
   *
   * @param comId company identifier
   * @param code  ${MODULE_NAME} code
   * @return {@code true} if found
   */
  boolean existsByComIdAndCode(int comId, String code);
}
EOF
echo "  created: $DST_JPA/${MODULE_NAME}JpaRepositoryInternal.java"

# ──────────────────────────────────────────────────
# 6. Presentation — REST controller + DTO
# ──────────────────────────────────────────────────
DST_CTRL="$SRC/presentation/web"
DST_DTO="$SRC/presentation/web/dto"
mkdir -p "$DST_DTO"

cat > "$DST_DTO/${MODULE_NAME}CreateRequest.java" << EOF
package com.company.boilerplate.presentation.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

/**
 * REST request body for creating a new ${MODULE_NAME}.
 *
 * @param comId company identifier; must be positive
 * @param code  unique code; must not be blank
 * @param name  display name; must not be blank
 */
public record ${MODULE_NAME}CreateRequest(
    @Positive int comId, @NotBlank String code, @NotBlank String name) {}
EOF
echo "  created: $DST_DTO/${MODULE_NAME}CreateRequest.java"

cat > "$DST_DTO/${MODULE_NAME}Response.java" << EOF
package com.company.boilerplate.presentation.web.dto;

import com.company.boilerplate.application.${MODULE_LOWER}.result.${MODULE_NAME}Result;
import com.company.boilerplate.domain.${MODULE_LOWER}.model.${MODULE_NAME}Status;

/**
 * REST response for a single ${MODULE_NAME}.
 *
 * @param id     identifier
 * @param comId  company identifier
 * @param code   unique code
 * @param name   display name
 * @param status current status
 */
public record ${MODULE_NAME}Response(int id, int comId, String code, String name, ${MODULE_NAME}Status status) {

  /**
   * Converts a service result to the REST response format.
   *
   * @param result application layer result
   * @return response DTO
   */
  public static ${MODULE_NAME}Response from(${MODULE_NAME}Result result) {
    return new ${MODULE_NAME}Response(
        result.id(), result.comId(), result.code(), result.name(), result.status());
  }
}
EOF
echo "  created: $DST_DTO/${MODULE_NAME}Response.java"

cat > "$DST_CTRL/${MODULE_NAME}Controller.java" << EOF
package com.company.boilerplate.presentation.web;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.company.boilerplate.application.${MODULE_LOWER}.${MODULE_NAME}Service;
import com.company.boilerplate.application.${MODULE_LOWER}.command.Create${MODULE_NAME}Command;
import com.company.boilerplate.presentation.web.dto.${MODULE_NAME}CreateRequest;
import com.company.boilerplate.presentation.web.dto.${MODULE_NAME}Response;

/**
 * Inbound REST adapter for ${MODULE_NAME} — parse request, map to Command, call service.
 *
 * <p>Contains no business logic; does not access persistence directly (ADR-0001).
 */
@RestController
@RequestMapping("/api/v1/${MODULE_LOWER}s")
public class ${MODULE_NAME}Controller {

  private final ${MODULE_NAME}Service ${MODULE_LOWER}Service;

  /**
   * Constructs the controller with its application service.
   *
   * @param ${MODULE_LOWER}Service application service for ${MODULE_NAME}
   */
  public ${MODULE_NAME}Controller(${MODULE_NAME}Service ${MODULE_LOWER}Service) {
    this.${MODULE_LOWER}Service = ${MODULE_LOWER}Service;
  }

  /**
   * Creates a new ${MODULE_NAME}.
   *
   * @param request validated request body
   * @return 201 Created with the persisted ${MODULE_LOWER}
   */
  @PostMapping
  public ResponseEntity<${MODULE_NAME}Response> create(@Valid @RequestBody ${MODULE_NAME}CreateRequest request) {
    Create${MODULE_NAME}Command cmd =
        new Create${MODULE_NAME}Command(request.comId(), request.code(), request.name());
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(${MODULE_NAME}Response.from(${MODULE_LOWER}Service.create(cmd)));
  }

  /**
   * Returns a ${MODULE_NAME} by its identifier.
   *
   * @param comId company identifier
   * @param id    ${MODULE_LOWER} identifier
   * @return 200 OK with the ${MODULE_LOWER} details
   */
  @GetMapping("/{id}")
  public ResponseEntity<${MODULE_NAME}Response> getById(
      @RequestParam int comId, @PathVariable int id) {
    return ResponseEntity.ok(${MODULE_NAME}Response.from(${MODULE_LOWER}Service.getById(comId, id)));
  }
}
EOF
echo "  created: $DST_CTRL/${MODULE_NAME}Controller.java"

# ──────────────────────────────────────────────────
# 7. Unit test skeleton
# ──────────────────────────────────────────────────
DST_TEST="$TST/application/$MODULE_LOWER"
mkdir -p "$DST_TEST"

cat > "$DST_TEST/${MODULE_NAME}ServiceTest.java" << EOF
package com.company.boilerplate.application.${MODULE_LOWER};

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.company.boilerplate.application.${MODULE_LOWER}.command.Create${MODULE_NAME}Command;
import com.company.boilerplate.application.${MODULE_LOWER}.result.${MODULE_NAME}Result;
import com.company.boilerplate.domain.${MODULE_LOWER}.model.${MODULE_NAME}Status;
import com.company.boilerplate.domain.${MODULE_LOWER}.repository.${MODULE_NAME}Repository;
import com.company.boilerplate.domain.exception.ConflictException;

/**
 * Unit tests for {@link ${MODULE_NAME}Service}.
 */
@ExtendWith(MockitoExtension.class)
class ${MODULE_NAME}ServiceTest {

  @Mock
  ${MODULE_NAME}Repository ${MODULE_LOWER}Repository;

  @InjectMocks
  ${MODULE_NAME}Service service;

  @Test
  void create_success() {
    Create${MODULE_NAME}Command cmd = new Create${MODULE_NAME}Command(1, "CODE01", "Name One");
    ${MODULE_NAME}Result expected = new ${MODULE_NAME}Result(1, 1, "CODE01", "Name One", ${MODULE_NAME}Status.DRAFT);

    when(${MODULE_LOWER}Repository.existsByCode(1, "CODE01")).thenReturn(false);
    when(${MODULE_LOWER}Repository.save(any())).thenReturn(expected);

    ${MODULE_NAME}Result result = service.create(cmd);

    assertThat(result).isEqualTo(expected);
  }

  @Test
  void create_duplicateCode_throwsConflict() {
    Create${MODULE_NAME}Command cmd = new Create${MODULE_NAME}Command(1, "DUP", "Name");
    when(${MODULE_LOWER}Repository.existsByCode(1, "DUP")).thenReturn(true);

    assertThatThrownBy(() -> service.create(cmd))
        .isInstanceOf(ConflictException.class);
  }
}
EOF
echo "  created: $DST_TEST/${MODULE_NAME}ServiceTest.java"

# ──────────────────────────────────────────────────
# Done
# ──────────────────────────────────────────────────
echo ""
echo "Module $MODULE_NAME created successfully."
echo ""
echo "Next steps:"
echo "  1. Add Liquibase changeset: src/main/resources/db/changelog/0xxx-create-${MODULE_LOWER}.xml"
echo "  2. Register entity in DataSourceConfig if needed"
echo "  3. Run: mvn test"
echo "  4. Add @SpringBootTest IT if needed (extends BaseIT)"
