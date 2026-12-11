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
        .and().doNotHaveSimpleName("package-info")
        .should().dependOnClassesThat().resideInAnyPackage(
            "org.springframework..", "jakarta.persistence..", "org.hibernate..", "java.sql..", "javax.sql..")
        .check(operations);
  }

  @Test
  void catalogWebAdaptersDoNotReachPersistence() {
    noClasses()
        .that().resideInAPackage("..catalog.adapter.in..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..catalog.adapter.out..", "org.springframework.jdbc..", "org.springframework.data..", "jakarta.persistence..")
        .check(operations);
  }

  @Test
  void catalogDomainDependsOnlyOnItself() {
    noClasses()
        .that().resideInAPackage("..catalog.domain..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..catalog.application..", "..catalog.adapter..", "..foundation..")
        .check(operations);
  }

  @Test
  void foundationDoesNotDependOnCatalog() {
    noClasses()
        .that().resideInAPackage("..operations.foundation..")
        .should().dependOnClassesThat().resideInAPackage("..operations.catalog..")
        .check(operations);
  }

  @Test
  void catalogApplicationUsesOnlyFoundationPorts() {
    noClasses()
        .that().resideInAPackage("..catalog.application..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..foundation.adapter..", "..foundation.config..", "org.springframework.jdbc..", "org.springframework.web..")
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
        .that().resideInAnyPackage("..adapter.web..", "..adapter.in.web..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..adapter.persistence..", "..adapter.out.persistence..", "org.springframework.data..")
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
  void ingredientsDomainDependsOnlyOnItself() {
    noClasses()
        .that().resideInAPackage("..ingredients.domain..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..ingredients.application..", "..ingredients.adapter..", "..foundation..", "..catalog..")
        .check(operations);
  }

  @Test
  void ingredientsAndCatalogDoNotReachEachOther() {
    noClasses()
        .that().resideInAPackage("..operations.ingredients..")
        .should().dependOnClassesThat().resideInAPackage("..operations.catalog..")
        .check(operations);
    noClasses()
        .that().resideInAPackage("..operations.catalog..")
        .should().dependOnClassesThat().resideInAPackage("..operations.ingredients..")
        .check(operations);
  }

  @Test
  void foundationDoesNotDependOnIngredients() {
    noClasses()
        .that().resideInAPackage("..operations.foundation..")
        .should().dependOnClassesThat().resideInAPackage("..operations.ingredients..")
        .check(operations);
  }

  @Test
  void ingredientsApplicationUsesOnlyFoundationPorts() {
    noClasses()
        .that().resideInAPackage("..ingredients.application..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..foundation.adapter..", "..foundation.config..", "org.springframework.jdbc..", "org.springframework.web..")
        .check(operations);
  }

  @Test
  void ingredientsWebAdaptersDoNotReachPersistence() {
    noClasses()
        .that().resideInAPackage("..ingredients.adapter.in..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..ingredients.adapter.out..", "org.springframework.jdbc..", "org.springframework.data..", "jakarta.persistence..")
        .check(operations);
  }

  @Test
  void inventoryDomainDependsOnlyOnItselfAndMeasurements() {
    noClasses()
        .that().resideInAPackage("..inventory.domain..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..inventory.application..", "..inventory.adapter..", "..foundation..", "..catalog..",
            "..ingredients.application..", "..ingredients.adapter..", "..ingredients.domain.ingredient..",
            "..ingredients.domain.category..", "..ingredients.domain.shared..")
        .check(operations);
  }

  @Test
  void inventoryUsesOnlyTheMeasurementInterfaceOfIngredients() {
    noClasses()
        .that().resideInAPackage("..operations.inventory..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..ingredients.application..", "..ingredients.adapter..", "..ingredients.domain.ingredient..",
            "..ingredients.domain.category..", "..ingredients.domain.shared..", "..operations.catalog..")
        .check(operations);
    noClasses()
        .that().resideInAnyPackage("..operations.ingredients..", "..operations.catalog..", "..operations.foundation..")
        .should().dependOnClassesThat().resideInAPackage("..operations.inventory..")
        .check(operations);
  }

  @Test
  void inventoryApplicationUsesOnlyFoundationPorts() {
    noClasses()
        .that().resideInAPackage("..inventory.application..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..foundation.adapter..", "..foundation.config..", "org.springframework.jdbc..", "org.springframework.web..")
        .check(operations);
  }

  @Test
  void inventoryWebAdaptersDoNotReachPersistence() {
    noClasses()
        .that().resideInAPackage("..inventory.adapter.in..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..inventory.adapter.out..", "org.springframework.jdbc..", "org.springframework.data..", "jakarta.persistence..")
        .check(operations);
  }

  @Test
  void recipesDomainDependsOnlyOnItselfAndMeasurements() {
    noClasses()
        .that().resideInAPackage("..recipes.domain..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..recipes.application..", "..recipes.adapter..", "..foundation..", "..catalog..", "..inventory..",
            "..ingredients.application..", "..ingredients.adapter..", "..ingredients.domain.ingredient..",
            "..ingredients.domain.category..", "..ingredients.domain.shared..")
        .check(operations);
  }

  @Test
  void recipesUseOnlyTheMeasurementInterfaceAndNothingDependsOnRecipes() {
    noClasses()
        .that().resideInAPackage("..operations.recipes..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..ingredients.application..", "..ingredients.adapter..", "..ingredients.domain.ingredient..",
            "..ingredients.domain.category..", "..ingredients.domain.shared..", "..operations.catalog..",
            "..operations.inventory..")
        .check(operations);
    noClasses()
        .that().resideInAnyPackage(
            "..operations.ingredients..", "..operations.catalog..", "..operations.inventory..", "..operations.foundation..")
        .should().dependOnClassesThat().resideInAPackage("..operations.recipes..")
        .check(operations);
  }

  @Test
  void recipesApplicationUsesOnlyFoundationPorts() {
    noClasses()
        .that().resideInAPackage("..recipes.application..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..foundation.adapter..", "..foundation.config..", "org.springframework.jdbc..", "org.springframework.web..")
        .check(operations);
  }

  @Test
  void recipesWebAdaptersDoNotReachPersistence() {
    noClasses()
        .that().resideInAPackage("..recipes.adapter.in..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..recipes.adapter.out..", "org.springframework.jdbc..", "org.springframework.data..", "jakarta.persistence..")
        .check(operations);
  }

  @Test
  void costingDomainDependsOnlyOnItselfAndMeasurements() {
    noClasses()
        .that().resideInAPackage("..costing.domain..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..costing.application..", "..costing.adapter..", "..foundation..")
        .check(operations);
  }

  @Test
  void costingUsesOnlyTheMeasurementInterfaceAndNothingDependsOnCosting() {
    noClasses()
        .that().resideInAPackage("..operations.costing..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..ingredients.application..", "..ingredients.adapter..", "..ingredients.domain.ingredient..",
            "..ingredients.domain.category..", "..ingredients.domain.shared..", "..operations.catalog..",
            "..operations.inventory..", "..operations.recipes..")
        .check(operations);
    noClasses()
        .that().resideInAnyPackage(
            "..operations.ingredients..", "..operations.catalog..", "..operations.inventory..", "..operations.recipes..",
            "..operations.foundation..")
        .should().dependOnClassesThat().resideInAPackage("..operations.costing..")
        .check(operations);
  }

  @Test
  void costingApplicationUsesOnlyFoundationPorts() {
    noClasses()
        .that().resideInAPackage("..costing.application..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..foundation.adapter..", "..foundation.config..", "org.springframework.jdbc..", "org.springframework.web..")
        .check(operations);
  }

  @Test
  void costingWebAdaptersDoNotReachPersistence() {
    noClasses()
        .that().resideInAPackage("..costing.adapter.in..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..costing.adapter.out..", "org.springframework.jdbc..", "org.springframework.data..", "jakarta.persistence..")
        .check(operations);
  }

  @Test
  void menuDomainDependsOnlyOnItselfAndCatalogMoney() {
    noClasses()
        .that().resideInAPackage("..menu.domain..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..menu.application..", "..menu.adapter..", "..foundation..", "..catalog.application..",
            "..catalog.adapter..", "..catalog.domain.product..", "..catalog.domain.category..", "..ingredients..",
            "..inventory..", "..recipes..", "..costing..")
        .check(operations);
  }

  @Test
  void menuUsesOnlyTheMoneyInterfaceOfCatalogAndNothingDependsOnMenu() {
    noClasses()
        .that().resideInAPackage("..operations.menu..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..catalog.application..", "..catalog.adapter..", "..catalog.domain.product..",
            "..catalog.domain.category..", "..operations.ingredients..", "..operations.inventory..",
            "..operations.recipes..", "..operations.costing..")
        .check(operations);
    noClasses()
        .that().resideInAnyPackage(
            "..operations.ingredients..", "..operations.catalog..", "..operations.inventory..", "..operations.recipes..",
            "..operations.costing..", "..operations.foundation..")
        .should().dependOnClassesThat().resideInAPackage("..operations.menu..")
        .check(operations);
  }

  @Test
  void menuApplicationUsesOnlyFoundationPorts() {
    noClasses()
        .that().resideInAPackage("..menu.application..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..foundation.adapter..", "..foundation.config..", "org.springframework.jdbc..", "org.springframework.web..")
        .check(operations);
  }

  @Test
  void menuWebAdaptersDoNotReachPersistence() {
    noClasses()
        .that().resideInAPackage("..menu.adapter.in..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "..menu.adapter.out..", "org.springframework.jdbc..", "org.springframework.data..", "jakarta.persistence..")
        .check(operations);
  }

  @Test
  void quantitiesNeverUseBinaryFloatingPoint() {
    noClasses()
        .that().resideInAnyPackage("..ingredients..", "..inventory..", "..recipes..", "..costing..", "..menu..")
        .should().dependOnClassesThat().haveFullyQualifiedName("java.lang.Double")
        .orShould().dependOnClassesThat().haveFullyQualifiedName("java.lang.Float")
        .orShould().dependOnClassesThat().haveFullyQualifiedName("double")
        .orShould().dependOnClassesThat().haveFullyQualifiedName("float")
        .check(operations);
  }

  @Test
  void modulithVerifiesFoundationCatalogIngredientsInventoryRecipesCostingAndMenuModules() {
    ApplicationModules modules = ApplicationModules.of(OperationsApplication.class);
    modules.verify();
    org.assertj.core.api.Assertions.assertThat(modules.stream().map(module -> module.getIdentifier().toString()))
        .containsExactlyInAnyOrder("foundation", "catalog", "ingredients", "inventory", "recipes", "costing", "menu");
  }
}
