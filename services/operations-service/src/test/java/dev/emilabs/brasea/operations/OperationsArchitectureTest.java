package dev.emilabs.brasea.operations;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

class OperationsArchitectureTest {

  private final JavaClasses operations = new ClassFileImporter()
      .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
      .importPackages("dev.emilabs.brasea.operations");

  @Test
  void domainDoesNotDependOnSpringOrJpa() {
    noClasses()
        .that().resideInAPackage("..domain..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "org.springframework..", "jakarta.persistence..", "org.hibernate..")
        .check(operations);
  }

  @Test
  void applicationDoesNotDependOnConcreteAdapters() {
    noClasses()
        .that().resideInAPackage("..application..")
        .should().dependOnClassesThat().resideInAPackage("..adapter..")
        .check(operations);
  }

  @Test
  void controllersDoNotUseRepositories() {
    noClasses()
        .that().resideInAPackage("..adapter.web..")
        .should().dependOnClassesThat().resideInAnyPackage("..adapter.persistence..", "org.springframework.data..")
        .check(operations);
  }

  @Test
  void externalIntegrationStaysBehindThePort() {
    noClasses()
        .that().resideOutsideOfPackages("..adapter.identity..", "..foundation.config..")
        .should().dependOnClassesThat().resideInAPackage("..adapter.identity..")
        .check(operations);
  }

  @Test
  void layersStayFreeOfCycles() {
    layeredArchitecture()
        .consideringOnlyDependenciesInLayers()
        .layer("domain").definedBy("..domain..")
        .layer("application").definedBy("..application..")
        .layer("adapter").definedBy("..adapter..")
        .whereLayer("domain").mayOnlyBeAccessedByLayers("application", "adapter")
        .whereLayer("application").mayOnlyBeAccessedByLayers("adapter")
        .check(operations);
  }

  @Test
  void modulithVerifiesTheFoundationModule() {
    ApplicationModules.of(OperationsApplication.class).verify();
  }
}
