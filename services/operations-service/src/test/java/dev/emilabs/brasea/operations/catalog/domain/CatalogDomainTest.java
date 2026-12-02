package dev.emilabs.brasea.operations.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.emilabs.brasea.operations.catalog.domain.category.CategoryName;
import dev.emilabs.brasea.operations.catalog.domain.category.ProductCategory;
import dev.emilabs.brasea.operations.catalog.domain.product.Product;
import dev.emilabs.brasea.operations.catalog.domain.product.ProductName;
import dev.emilabs.brasea.operations.catalog.domain.product.ProductSku;
import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogRuleViolation;
import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogStatus;
import dev.emilabs.brasea.operations.catalog.domain.shared.Money;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CatalogDomainTest {

  private static final Instant T0 = Instant.parse("2026-12-01T10:00:00Z");
  private static final Instant T1 = T0.plusSeconds(60);
  private final UUID organizationId = UUID.randomUUID();

  @Test
  void validProductStartsActiveAtVersionZero() {
    Product product = product();
    assertThat(product.status()).isEqualTo(CatalogStatus.ACTIVE);
    assertThat(product.version()).isZero();
    assertThat(product.sku().value()).isEqualTo("PIC-001");
    assertThat(product.basePrice().plain()).isEqualTo("42.90");
    assertThat(product.name().value()).isEqualTo("Picanha na brasa");
  }

  @Test
  void namesAreNormalizedAndValidated() {
    assertThat(new ProductName("  Picanha \t  na   brasa ").value()).isEqualTo("Picanha na brasa");
    assertViolation(() -> new ProductName("x"), "PRODUCT_VALIDATION_FAILED");
    assertViolation(() -> new ProductName("a".repeat(121)), "PRODUCT_VALIDATION_FAILED");
    assertViolation(() -> new ProductName("Nome\u0007"), "PRODUCT_VALIDATION_FAILED");
    assertViolation(() -> new ProductName(null), "PRODUCT_VALIDATION_FAILED");
    assertThat(new CategoryName(" Grelhados ").key()).isEqualTo("grelhados");
    assertViolation(() -> new CategoryName(" "), "CATEGORY_VALIDATION_FAILED");
    assertViolation(() -> new CategoryName("c".repeat(81)), "CATEGORY_VALIDATION_FAILED");
  }

  @Test
  void skuIsNormalizedAndRestricted() {
    assertThat(new ProductSku("  pic-001 ").value()).isEqualTo("PIC-001");
    assertThat(new ProductSku("A").value()).isEqualTo("A");
    assertViolation(() -> new ProductSku(""), "PRODUCT_VALIDATION_FAILED");
    assertViolation(() -> new ProductSku("-ABC"), "PRODUCT_VALIDATION_FAILED");
    assertViolation(() -> new ProductSku("ABC-"), "PRODUCT_VALIDATION_FAILED");
    assertViolation(() -> new ProductSku("AB C"), "PRODUCT_VALIDATION_FAILED");
    assertViolation(() -> new ProductSku("PIÇ"), "PRODUCT_VALIDATION_FAILED");
    assertViolation(() -> new ProductSku("A".repeat(33)), "PRODUCT_VALIDATION_FAILED");
    assertViolation(() -> new ProductSku("x'; drop table products;--"), "PRODUCT_VALIDATION_FAILED");
  }

  @Test
  void moneyIsPreciseAndNeverRoundedSilently() {
    assertThat(Money.parse("10", "BRL").plain()).isEqualTo("10.00");
    assertThat(Money.parse("10.5", "BRL").plain()).isEqualTo("10.50");
    assertThat(Money.parse("999999.99", "BRL").plain()).isEqualTo("999999.99");
    assertThat(Money.parse("0.01", "BRL").plain()).isEqualTo("0.01");
    assertThat(new Money(new BigDecimal("12.500"), "BRL").plain()).isEqualTo("12.50");
    assertThat(Money.parse("12.5", "BRL")).isEqualTo(Money.parse("12.50", "BRL"));
    assertViolation(() -> Money.parse("10.999", "BRL"), "PRODUCT_VALIDATION_FAILED");
    assertViolation(() -> new Money(new BigDecimal("10.001"), "BRL"), "PRODUCT_VALIDATION_FAILED");
    assertViolation(() -> Money.parse("-1.00", "BRL"), "PRODUCT_VALIDATION_FAILED");
    assertViolation(() -> Money.parse("0", "BRL"), "PRODUCT_VALIDATION_FAILED");
    assertViolation(() -> Money.parse("0.00", "BRL"), "PRODUCT_VALIDATION_FAILED");
    assertViolation(() -> Money.parse("1000000.00", "BRL"), "PRODUCT_VALIDATION_FAILED");
    assertViolation(() -> Money.parse("1e3", "BRL"), "PRODUCT_VALIDATION_FAILED");
    assertViolation(() -> Money.parse("10,50", "BRL"), "PRODUCT_VALIDATION_FAILED");
    assertViolation(() -> Money.parse("10.50", "USD"), "PRODUCT_VALIDATION_FAILED");
    assertViolation(() -> Money.parse("10.50", "brl"), "PRODUCT_VALIDATION_FAILED");
    assertViolation(() -> Money.parse("10.50", null), "PRODUCT_VALIDATION_FAILED");
  }

  @Test
  void productRequiresCategoryAndCoherentState() {
    assertViolation(() -> Product.create(UUID.randomUUID(), organizationId, null, new ProductName("Picanha"), null,
        new ProductSku("P1"), Money.parse("10", "BRL"), T0), "PRODUCT_VALIDATION_FAILED");
    assertViolation(() -> Product.restore(UUID.randomUUID(), organizationId, UUID.randomUUID(), new ProductName("Picanha"),
        null, new ProductSku("P1"), Money.parse("10", "BRL"), CatalogStatus.ACTIVE, T1, T0, 0), "PRODUCT_VALIDATION_FAILED");
    assertViolation(() -> Product.restore(UUID.randomUUID(), organizationId, UUID.randomUUID(), new ProductName("Picanha"),
        null, new ProductSku("P1"), Money.parse("10", "BRL"), CatalogStatus.ACTIVE, T0, T0, -1), "PRODUCT_VALIDATION_FAILED");
    assertViolation(() -> Product.create(UUID.randomUUID(), null, UUID.randomUUID(), new ProductName("Picanha"), null,
        new ProductSku("P1"), Money.parse("10", "BRL"), T0), "PRODUCT_VALIDATION_FAILED");
  }

  @Test
  void updateWithoutEffectDoesNotBumpVersion() {
    Product product = product();
    var changed = product.update(new Product.Changes(
        new ProductName(" Picanha na brasa "), new ProductSku("pic-001"), product.categoryId(), true,
        "Corte nobre", Money.parse("42.9", "BRL")), T1);
    assertThat(changed).isEmpty();
    assertThat(product.version()).isZero();
    assertThat(product.updatedAt()).isEqualTo(T0);
  }

  @Test
  void updateRecordsOnlyChangedFields() {
    Product product = product();
    UUID newCategory = UUID.randomUUID();
    var changed = product.update(new Product.Changes(
        null, null, newCategory, true, null, Money.parse("45.00", "BRL")), T1);
    assertThat(changed).containsExactly("categoryId", "description", "basePrice");
    assertThat(product.version()).isEqualTo(1);
    assertThat(product.description()).isNull();
    assertThat(product.updatedAt()).isEqualTo(T1);
    assertThat(product.organizationId()).isEqualTo(organizationId);
  }

  @Test
  void archiveAndReactivateAreIdempotentTransitions() {
    Product product = product();
    assertThat(product.archive(T1)).containsExactly("status");
    assertThat(product.status()).isEqualTo(CatalogStatus.ARCHIVED);
    assertThat(product.archive(T1)).isEmpty();
    assertThat(product.version()).isEqualTo(1);
    assertThat(product.reactivate(T1)).containsExactly("status");
    assertThat(product.reactivate(T1)).isEmpty();
    assertThat(product.version()).isEqualTo(2);
  }

  @Test
  void categoryInUseCannotBeArchivedAndArchivedRejectsProducts() {
    ProductCategory category = ProductCategory.create(UUID.randomUUID(), organizationId, new CategoryName("Grelhados"), null, T0);
    assertViolation(() -> category.archive(1, T1), "CATEGORY_IN_USE");
    assertThat(category.status()).isEqualTo(CatalogStatus.ACTIVE);
    category.requireAcceptsProducts();
    assertThat(category.archive(0, T1)).containsExactly("status");
    assertViolation(category::requireAcceptsProducts, "CATEGORY_ARCHIVED");
    assertThat(category.archive(5, T1)).isEmpty();
    assertThat(category.reactivate(T1)).containsExactly("status");
    assertThat(category.version()).isEqualTo(2);
  }

  @Test
  void categoryUpdateWithoutEffectKeepsVersion() {
    ProductCategory category = ProductCategory.create(UUID.randomUUID(), organizationId, new CategoryName("Grelhados"), "Brasa", T0);
    assertThat(category.update(new CategoryName("Grelhados"), true, " Brasa ", T1)).isEmpty();
    assertThat(category.version()).isZero();
    assertThat(category.update(new CategoryName("Grelhados da casa"), false, null, T1)).containsExactly("name");
    assertThat(category.description()).isEqualTo("Brasa");
    assertThat(category.version()).isEqualTo(1);
    assertViolation(() -> category.update(null, true, "d".repeat(501), T1), "CATEGORY_VALIDATION_FAILED");
  }

  private Product product() {
    return Product.create(UUID.randomUUID(), organizationId, UUID.randomUUID(), new ProductName("Picanha na brasa"),
        "Corte nobre", new ProductSku("pic-001"), Money.parse("42.90", "BRL"), T0);
  }

  private static void assertViolation(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, String code) {
    assertThatThrownBy(call).isInstanceOf(CatalogRuleViolation.class).extracting("code").isEqualTo(code);
  }
}
