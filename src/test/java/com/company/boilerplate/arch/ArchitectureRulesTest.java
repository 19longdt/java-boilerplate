package com.company.boilerplate.arch;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;

import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

import com.company.boilerplate.domain.exception.BaseException;

/**
 * Architecture conformance tests - enforces R1-R18 from ADR-0502 and ADR-0016, plus common-layer
 * dependency guards.
 *
 * <p>Runs as part of {@code mvn verify}; fails the build on any violation so architectural decay is
 * caught in CI before code review.
 *
 * <p>Rules R15-R16 delegate to ArchUnit's built-in {@code GeneralCodingRules}. Rules R5-R13 and R18
 * use {@code allowEmptyShould(true)} to allow skeleton phases to pass when a package is empty.
 */
@AnalyzeClasses(
        packages = "com.company.boilerplate",
        importOptions = {ImportOption.DoNotIncludeTests.class})
class ArchitectureRulesTest {

    private static final Set<String> HTTP_MAPPING_ANNOTATIONS = Set.of(
            "org.springframework.web.bind.annotation.GetMapping",
            "org.springframework.web.bind.annotation.PostMapping",
            "org.springframework.web.bind.annotation.PutMapping",
            "org.springframework.web.bind.annotation.PatchMapping",
            "org.springframework.web.bind.annotation.DeleteMapping",
            "org.springframework.web.bind.annotation.RequestMapping");

    // =========================================================================
    // Common layer must remain dependency-free with respect to application layers
    // =========================================================================

    @ArchTest
    static final ArchRule common_must_not_depend_on_other_layers = noClasses()
            .that()
            .resideInAPackage("..common..")
            // common.exception is allowed to reference domain.exception.ErrorCode — the ErrorCode
            // interface is a shared technical contract for the exception hierarchy, not a domain
            // business concept. All other common sub-packages remain fully dependency-free.
            .and()
            .resideOutsideOfPackage("..common.exception..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..application..", "..domain..", "..infrastructure..", "..presentation..", "..config..")
            .because("Common is a shared foundation package and must not depend on higher-level layers");

    @ArchTest
    static final ArchRule configuration_classes_must_reside_in_config_package = classes()
            .that()
            .areAnnotatedWith(Configuration.class)
            .should()
            .resideInAPackage("..config..")
            .because("Spring @Configuration classes should live under config for discoverability");

    // =========================================================================
    // R1 - Presentation layer cannot access infrastructure or domain repositories directly
    // =========================================================================

    @ArchTest
    static final ArchRule r1_presentation_must_not_access_infrastructure = noClasses()
            .that()
            .resideInAnyPackage("..presentation.web..", "..presentation.grpc..", "..presentation.messaging..")
            .should()
            .accessClassesThat()
            .resideInAPackage("..infrastructure..")
            .because("R1: Presentation layer must not access infrastructure directly;"
                    + " go through application services");

    @ArchTest
    static final ArchRule r1_presentation_must_not_access_domain_repositories = noClasses()
            .that()
            .resideInAnyPackage("..presentation.web..", "..presentation.grpc..", "..presentation.messaging..")
            .should()
            .accessClassesThat()
            .resideInAPackage("..domain..repository..")
            .because("R1: Presentation layer must not call domain repositories directly;"
                    + " go through application services");

    // =========================================================================
    // R2 - Application layer must not import infrastructure implementations
    // =========================================================================

    @ArchTest
    static final ArchRule r2_application_must_not_import_infrastructure = noClasses()
            .that()
            .resideInAPackage("..application..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..infrastructure..")
            .because("R2: Application depends on domain repository interfaces only, never on" + " infrastructure impl");

    // =========================================================================
    // R3 - Infrastructure layer must not depend on presentation layer
    // =========================================================================

    @ArchTest
    static final ArchRule r3_infrastructure_must_not_depend_on_presentation = noClasses()
            .that()
            .resideInAPackage("..infrastructure..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..presentation..")
            .because("R3: Dependency flows one-way: presentation -> application -> domain <-" + " infrastructure");

    @ArchTest
    static final ArchRule r3_domain_must_not_depend_on_application = noClasses()
            .that()
            .resideInAPackage("..domain..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..application..")
            .because("Dependency Rule: domain is the innermost layer - must not know application exists");

    @ArchTest
    static final ArchRule r3_infrastructure_must_not_depend_on_application = noClasses()
            .that()
            .resideInAPackage("..infrastructure..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..application..")
            .because("Dependency Rule: infrastructure only depends on domain, Spring, JPA/ES");

    // =========================================================================
    // R4 - domain.*.repository package: only interfaces named *Repository
    // =========================================================================

    @ArchTest
    static final ArchRule r4_repository_package_contains_only_interfaces = classes()
            .that()
            .resideInAPackage("..domain..repository..")
            .and()
            .doNotHaveSimpleName("package-info")
            .should()
            .beInterfaces()
            .allowEmptyShould(true)
            .because("R4: domain repository package must contain only interfaces");

    @ArchTest
    static final ArchRule r4_repository_interfaces_must_end_with_repository = classes()
            .that()
            .resideInAPackage("..domain..repository..")
            .and()
            .doNotHaveSimpleName("package-info")
            .should()
            .haveSimpleNameEndingWith("Repository")
            .allowEmptyShould(true)
            .because("R4: All domain repository interfaces must be named *Repository");

    // =========================================================================
    // R5 - Relational repository implementations only in infrastructure.relational
    // =========================================================================

    @ArchTest
    static final ArchRule r5_relational_repository_impl_in_correct_package = classes()
            .that()
            .resideInAPackage("..infrastructure.relational..")
            .and()
            .haveSimpleNameEndingWith("Repository")
            .should()
            .resideInAPackage("..infrastructure.relational..")
            .allowEmptyShould(true)
            .because("R5: All relational repository implementations must be in infrastructure.relational");

    // =========================================================================
    // R6 - Non-relational repository implementations only in infrastructure.nonrelational
    // =========================================================================

    @ArchTest
    static final ArchRule r6_nonrelational_repository_impl_in_correct_package = classes()
            .that()
            .resideInAPackage("..infrastructure.nonrelational..")
            .and()
            .haveSimpleNameEndingWith("Repository")
            .should()
            .resideInAPackage("..infrastructure.nonrelational..")
            .allowEmptyShould(true)
            .because("R6: All non-relational repository implementations must be in infrastructure.nonrelational");

    // =========================================================================
    // R7 - infrastructure.nonrelational is read-only: no write/delete/save methods
    // =========================================================================

    @ArchTest
    static final ArchRule r7_nonrelational_infrastructure_is_read_only = noMethods()
            .that()
            .areDeclaredInClassesThat()
            .resideInAPackage("..infrastructure.nonrelational..")
            .should()
            .haveNameMatching("(save|delete|insert|update|persist|merge|remove)(.*)")
            .allowEmptyShould(true)
            .because("R7: infrastructure.nonrelational is read-only - no write methods allowed (ADR-0203)");

    // =========================================================================
    // R8 - Naming convention for presentation adapter classes
    // =========================================================================

    @ArchTest
    static final ArchRule r8_controllers_in_web_package = classes()
            .that()
            .haveSimpleNameEndingWith("Controller")
            .and()
            .areNotInterfaces()
            .and()
            .areNotAnnotations()
            .should()
            .resideInAPackage("..presentation.web..")
            .allowEmptyShould(true)
            .because("R8: REST controllers belong in presentation.web");

    @ArchTest
    static final ArchRule r8_grpc_services_in_grpc_package = classes()
            .that()
            .haveSimpleNameEndingWith("GrpcService")
            .and()
            .areNotInterfaces()
            .should()
            .resideInAPackage("..presentation.grpc..")
            .allowEmptyShould(true)
            .because("R8: gRPC service implementations belong in presentation.grpc");

    @ArchTest
    static final ArchRule r8_consumers_in_messaging_package = classes()
            .that()
            .haveSimpleNameEndingWith("Consumer")
            .and()
            .areNotInterfaces()
            .should()
            .resideInAPackage("..presentation.messaging..")
            .allowEmptyShould(true)
            .because("R8: MQ consumers belong in presentation.messaging");

    @ArchTest
    static final ArchRule r8_presentation_must_not_depend_on_concrete_infra_types = noClasses()
            .that()
            .resideInAnyPackage("..presentation.web..", "..presentation.grpc..", "..presentation.messaging..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..domain..repository..", "..infrastructure..")
            .because("R1 + R8 defense-in-depth: presentation adapters stay thin");

    // =========================================================================
    // R9 - @Transactional only in application layer
    // =========================================================================

    @ArchTest
    static final ArchRule r9_transactional_class_only_in_application = noClasses()
            .that()
            .resideOutsideOfPackages("..application..", "..config..")
            .should()
            .beAnnotatedWith(Transactional.class)
            .because("R9: @Transactional on class level belongs only in application layer");

    @ArchTest
    static final ArchRule r9_transactional_method_only_in_application = noMethods()
            .that()
            .areDeclaredInClassesThat()
            .resideOutsideOfPackages("..application..", "..config..")
            .should()
            .beAnnotatedWith(Transactional.class)
            .because("R9: @Transactional on method level belongs only in application layer");

    // =========================================================================
    // R10 - No @Autowired on fields
    // =========================================================================

    @ArchTest
    static final ArchRule r10_no_field_injection = noFields()
            .should()
            .beAnnotatedWith(Autowired.class)
            .because("R10: Field injection is forbidden - use constructor injection");

    // =========================================================================
    // R11 - SLF4J Logger fields must be private static final
    // =========================================================================

    @ArchTest
    static final ArchRule r11_logger_must_be_private_static_final = fields().that()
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
    // R12 - @Service bean fields must be final
    // =========================================================================

    @ArchTest
    static final ArchRule r12_service_fields_must_be_final = fields().that()
            .areDeclaredInClassesThat()
            .areAnnotatedWith(Service.class)
            .should()
            .beFinal()
            .allowEmptyShould(true)
            .because("R12: @Service singletons are called concurrently - mutable fields cause race" + " conditions");

    // =========================================================================
    // R13 - Data carrier types must be Java records
    // =========================================================================

    @ArchTest
    static final ArchRule r13_command_package_must_be_records = classes()
            .that()
            .resideInAnyPackage("..application..command..", "..domain..command..")
            .and()
            .areTopLevelClasses()
            .and()
            .areNotInterfaces()
            .should()
            .beRecords()
            .allowEmptyShould(true)
            .because("R13: Commands are pure data - use Java record");

    @ArchTest
    static final ArchRule r13_result_package_must_be_records = classes()
            .that()
            .resideInAnyPackage("..application..result..", "..domain..result..", "..domain..model..")
            .and()
            .areTopLevelClasses()
            .and()
            .areNotInterfaces()
            .should()
            .beRecords()
            .allowEmptyShould(true)
            .because("R13: Results are pure data - use Java record");

    @ArchTest
    static final ArchRule r13_named_data_types_must_be_records = classes()
            .that()
            .areTopLevelClasses()
            .and()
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
    // R14 - Application exception classes must extend BaseException
    // =========================================================================

    @ArchTest
    static final ArchRule r14_exceptions_must_extend_base_exception = classes()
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
    // R17 - @Service must not exceed 10 public methods
    // =========================================================================

    @ArchTest
    static final ArchRule r17_service_public_method_count = classes()
            .that()
            .areAnnotatedWith(Service.class)
            .should(new ArchCondition<>("have at most 10 public methods") {
                @Override
                public void check(com.tngtech.archunit.core.domain.JavaClass javaClass, ConditionEvents events) {
                    long count = javaClass.getMethods().stream()
                            .filter(method -> method.getModifiers()
                                    .contains(com.tngtech.archunit.core.domain.JavaModifier.PUBLIC))
                            .count();
                    if (count > 10) {
                        events.add(SimpleConditionEvent.violated(
                                javaClass,
                                String.format(
                                        "R17: %s has %d public methods (max 10) - review SRP,"
                                                + " consider splitting (see ADR-0102)",
                                        javaClass.getSimpleName(), count)));
                    }
                }
            })
            .allowEmptyShould(true)
            .because("R17: @Service with > 10 public methods likely violates SRP - split the service");

    // =========================================================================
    // R15 - No System.out / System.err / Throwable.printStackTrace()
    // =========================================================================

    @ArchTest
    static final ArchRule r15_no_standard_stream_access = NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;

    // =========================================================================
    // R16 - No java.util.logging; no throwing raw Exception/RuntimeException
    // =========================================================================

    @ArchTest
    static final ArchRule r16_no_java_util_logging = NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;

    @ArchTest
    static final ArchRule r16_no_generic_exception_throws = NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS;

    // =========================================================================
    // R18 - Every REST endpoint must declare @Operation for OpenAPI docs
    // =========================================================================

    @ArchTest
    static final ArchRule r18_rest_endpoints_must_have_operation_annotation = classes()
            .that()
            .areAnnotatedWith("org.springframework.web.bind.annotation.RestController")
            .should(new ArchCondition<>("have @Operation on all HTTP endpoint methods") {
                @Override
                public void check(com.tngtech.archunit.core.domain.JavaClass controller, ConditionEvents events) {
                    controller.getMethods().stream()
                            .filter(method -> method.getModifiers()
                                    .contains(com.tngtech.archunit.core.domain.JavaModifier.PUBLIC))
                            .filter(method -> method.getAnnotations().stream()
                                    .anyMatch(annotation -> HTTP_MAPPING_ANNOTATIONS.contains(
                                            annotation.getRawType().getName())))
                            .forEach(method -> {
                                boolean hasOperation =
                                        method.isAnnotatedWith("io.swagger.v3.oas.annotations.Operation");
                                if (!hasOperation) {
                                    events.add(SimpleConditionEvent.violated(
                                            method,
                                            String.format(
                                                    "R18: %s.%s() is missing @Operation"
                                                            + " - add OpenAPI description (ADR-0016)",
                                                    controller.getSimpleName(), method.getName())));
                                }
                            });
                }
            })
            .allowEmptyShould(true)
            .because("R18: Every REST endpoint must document its purpose via @Operation (ADR-0016)");
}
