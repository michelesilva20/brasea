package dev.emilabs.brasea.identity;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

class IdentityArchitectureTest {

  private final JavaClasses identity = new ClassFileImporter()
      .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
      .importPackages("dev.emilabs.brasea.identity");

  @Test
  void domainDoesNotDependOnSpringOrJpa() {
    noClasses()
        .that().resideInAPackage("..domain..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "org.springframework..", "jakarta.persistence..", "org.hibernate..")
        .check(identity);
  }

  @Test
  void applicationDoesNotDependOnConcreteAdapters() {
    noClasses()
        .that().resideInAPackage("..application..")
        .should().dependOnClassesThat().resideInAPackage("..adapter..")
        .check(identity);
  }

  @Test
  void controllersDoNotUseJpaRepositories() {
    noClasses()
        .that().resideInAPackage("..adapter.web..")
        .should().dependOnClassesThat().resideInAnyPackage("..adapter.persistence..", "org.springframework.data..")
        .check(identity);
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
        .check(identity);
  }
}
