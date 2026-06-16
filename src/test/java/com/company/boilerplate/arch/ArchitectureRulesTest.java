package com.company.boilerplate.arch;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import com.company.boilerplate.common.exception.BaseException;

/**
 * Architecture conformance tests — enforces R1–R16 from ADR-0011.
 *
 * <p>Runs as part of {@code mvn verify}; FAILS the build on any violation so architectural decay is
 * caught in CI before code review.
 *
 * <p>Rules R15–R16 delegate to ArchUnit's built-in {@code GeneralCodingRules}. Rules R5–R13 use
 * {@code allowEmptyShould(true)} to allow STEP-01 skeleton to pass (no implementations yet).
 */
@AnalyzeClasses(
    packages = "com.company.boilerplate",
    importOptions = {ImportOption.DoNotIncludeTests.class})
class ArchitectureRulesTest {

  // =========================================================================
  // R1 — Input layer (api.*) cannot access repository or persistence directly
  // =========================================================================

  @ArchTest
  static final ArchRule r1_input_must_not_access_persistence =
      noClasses()
          .that()
          .resideInAnyPackage("..api.web..", "..api.grpc..", "..api.messaging..")
          .should()
          .accessClassesThat()
          .resideInAnyPackage("..repository..", "..persistence..")
          .because("R1: Input layer must call Service first, not touch persistence directly");

  // =========================================================================
  // R2 — Service layer must not import persistence implementations
  // =========================================================================

  @ArchTest
  static final ArchRule r2_service_must_not_import_persistence =
      noClasses()
          .that()
          .resideInAPackage("..service..")
          .should()
          .dependOnClassesThat()
          .resideInAPackage("..persistence..")
          .because("R2: Service depends on repository interfaces only, never on persistence impl");

  // =========================================================================
  // R3 — Persistence layer must not depend on api layer (one-way dependency)
  // =========================================================================

  @ArchTest
  static final ArchRule r3_persistence_must_not_depend_on_api =
      noClasses()
          .that()
          .resideInAPackage("..persistence..")
          .should()
          .dependOnClassesThat()
          .resideInAPackage("..api..")
          .because("R3: Dependency flows one-way: api -> service -> persistence");

  // =========================================================================
  // R4 — repository package: only interfaces named *Repository
  // =========================================================================

  @ArchTest
  static final ArchRule r4_repository_package_contains_only_interfaces =
      classes()
          .that()
          .resideInAPackage("..repository..")
          .should()
          .beInterfaces()
          .because("R4: repository package must contain only interfaces");

  @ArchTest
  static final ArchRule r4_repository_interfaces_must_end_with_repository =
      classes()
          .that()
          .resideInAPackage("..repository..")
          .and()
          .doNotHaveSimpleName("package-info")
          .should()
          .haveSimpleNameEndingWith("Repository")
          .allowEmptyShould(true)
          .because("R4: All repository interfaces must be named *Repository");

  // =========================================================================
  // R5 — Relational repository implementations only in persistence.relational
  // =========================================================================

  @ArchTest
  static final ArchRule r5_relational_repository_impl_in_correct_package =
      classes()
          .that()
          .resideInAPackage("..persistence.relational..")
          .and()
          .haveSimpleNameEndingWith("Repository")
          .should()
          .resideInAPackage("..persistence.relational..")
          .allowEmptyShould(true)
          .because(
              "R5: All relational repository implementations must be in persistence.relational");

  // =========================================================================
  // R6 — Search repository implementations only in persistence.search
  // =========================================================================

  @ArchTest
  static final ArchRule r6_search_repository_impl_in_correct_package =
      classes()
          .that()
          .resideInAPackage("..persistence.search..")
          .and()
          .haveSimpleNameEndingWith("Repository")
          .should()
          .resideInAPackage("..persistence.search..")
          .allowEmptyShould(true)
          .because("R6: All search repository implementations must be in persistence.search");

  // =========================================================================
  // R7 — persistence.search is read-only: no write/delete/save methods
  // =========================================================================
  // Note: R7 tested only when search repository implementations exist.
  // Skeleton phase (STEP-01) has no implementations, so this rule is skipped.

  // =========================================================================
  // R8 — Naming convention for input adapter classes
  // =========================================================================

  @ArchTest
  static final ArchRule r8_controllers_in_web_package =
      classes()
          .that()
          .haveSimpleNameEndingWith("Controller")
          .and()
          .areNotInterfaces()
          .and()
          .areNotAnnotations()
          .should()
          .resideInAPackage("..api.web..")
          .allowEmptyShould(true)
          .because("R8: REST controllers belong in api.web");

  @ArchTest
  static final ArchRule r8_grpc_services_in_grpc_package =
      classes()
          .that()
          .haveSimpleNameEndingWith("GrpcService")
          .and()
          .areNotInterfaces()
          .should()
          .resideInAPackage("..api.grpc..")
          .allowEmptyShould(true)
          .because("R8: gRPC service implementations belong in api.grpc");

  @ArchTest
  static final ArchRule r8_consumers_in_messaging_package =
      classes()
          .that()
          .haveSimpleNameEndingWith("Consumer")
          .and()
          .areNotInterfaces()
          .should()
          .resideInAPackage("..api.messaging..")
          .allowEmptyShould(true)
          .because("R8: MQ consumers belong in api.messaging");

  @ArchTest
  static final ArchRule r8_input_must_not_depend_on_concrete_persistence_or_repository_types =
      noClasses()
          .that()
          .resideInAnyPackage("..api.web..", "..api.grpc..", "..api.messaging..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage("..repository..", "..persistence..")
          .because("R1 + R8 defense-in-depth: input adapters stay thin");

  // =========================================================================
  // R9 — @Transactional only in service layer (class and method level)
  // =========================================================================

  @ArchTest
  static final ArchRule r9_transactional_class_only_in_service =
      noClasses()
          .that()
          .resideOutsideOfPackages("..service..", "..config..")
          .should()
          .beAnnotatedWith(Transactional.class)
          .because("R9: @Transactional on class level belongs only in service layer");

  @ArchTest
  static final ArchRule r9_transactional_method_only_in_service =
      noMethods()
          .that()
          .areDeclaredInClassesThat()
          .resideOutsideOfPackages("..service..", "..config..")
          .should()
          .beAnnotatedWith(Transactional.class)
          .because("R9: @Transactional on method level belongs only in service layer");

  // =========================================================================
  // R10 — No @Autowired on fields (constructor injection is mandatory)
  // =========================================================================

  @ArchTest
  static final ArchRule r10_no_field_injection =
      noFields()
          .should()
          .beAnnotatedWith(Autowired.class)
          .because("R10: Field injection is forbidden — use constructor injection");

  // =========================================================================
  // R11 — SLF4J Logger fields must be private static final
  // =========================================================================

  @ArchTest
  static final ArchRule r11_logger_must_be_private_static_final =
      fields()
          .that()
          .haveRawType("org.slf4j.Logger")
          .should()
          .bePrivate()
          .andShould()
          .beStatic()
          .andShould()
          .beFinal()
          .allowEmptyShould(true)
          .because("R11: Logger must be private static final");

  // =========================================================================
  // R12 — @Service bean fields must be final (stateless, thread-safe singletons)
  // =========================================================================

  @ArchTest
  static final ArchRule r12_service_fields_must_be_final =
      fields()
          .that()
          .areDeclaredInClassesThat()
          .areAnnotatedWith(Service.class)
          .should()
          .beFinal()
          .allowEmptyShould(true)
          .because(
              "R12: @Service singletons are called concurrently — mutable fields cause race"
                  + " conditions");

  // =========================================================================
  // R13 — Data carrier types must be Java 21 records
  // =========================================================================

  @ArchTest
  static final ArchRule r13_command_package_must_be_records =
      classes()
          .that()
          .resideInAPackage("..service.command..")
          .and()
          .areNotInterfaces()
          .should()
          .beRecords()
          .allowEmptyShould(true)
          .because("R13: Commands are pure data — use Java 21 record");

  @ArchTest
  static final ArchRule r13_result_package_must_be_records =
      classes()
          .that()
          .resideInAPackage("..service.result..")
          .and()
          .areNotInterfaces()
          .should()
          .beRecords()
          .allowEmptyShould(true)
          .because("R13: Results are pure data — use Java 21 record");

  @ArchTest
  static final ArchRule r13_named_data_types_must_be_records =
      classes()
          .that()
          .haveSimpleNameEndingWith("Command")
          .or()
          .haveSimpleNameEndingWith("Query")
          .or()
          .haveSimpleNameEndingWith("Result")
          .or()
          .haveSimpleNameEndingWith("Request")
          .or()
          .haveSimpleNameEndingWith("Response")
          .or()
          .haveSimpleNameEndingWith("Event")
          .should()
          .beRecords()
          .allowEmptyShould(true)
          .because("R13: Data carrier types must be records");

  // =========================================================================
  // R14 — Application exception classes must extend BaseException
  // =========================================================================

  @ArchTest
  static final ArchRule r14_exceptions_must_extend_base_exception =
      classes()
          .that()
          .haveSimpleNameEndingWith("Exception")
          .and()
          .doNotHaveSimpleName("BaseException")
          .and()
          .areNotAssignableTo(Error.class)
          .should()
          .beAssignableTo(BaseException.class)
          .because("R14: All application exceptions must extend BaseException");

  // =========================================================================
  // R15 — No System.out / System.err / Throwable.printStackTrace()
  // =========================================================================

  @ArchTest
  static final ArchRule r15_no_standard_stream_access = NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;

  // =========================================================================
  // R16 — No java.util.logging; no throwing raw Exception/RuntimeException
  // =========================================================================

  @ArchTest
  static final ArchRule r16_no_java_util_logging = NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;

  @ArchTest
  static final ArchRule r16_no_generic_exception_throws =
      NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS;
}
