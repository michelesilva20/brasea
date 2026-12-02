package dev.emilabs.brasea.operations.catalog.application.usecase;

import dev.emilabs.brasea.operations.catalog.application.CatalogAccess;
import dev.emilabs.brasea.operations.catalog.application.CatalogFailure;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CatalogRequest;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.Created;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.ProductView;
import dev.emilabs.brasea.operations.catalog.application.CatalogSupport;
import dev.emilabs.brasea.operations.catalog.application.port.CatalogPorts.CatalogAuditLog;
import dev.emilabs.brasea.operations.catalog.application.port.CatalogPorts.CatalogIdempotency;
import dev.emilabs.brasea.operations.catalog.application.port.CatalogPorts.CategoryStore;
import dev.emilabs.brasea.operations.catalog.application.port.CatalogPorts.ProductStore;
import dev.emilabs.brasea.operations.catalog.domain.product.Product;
import dev.emilabs.brasea.operations.catalog.domain.product.ProductName;
import dev.emilabs.brasea.operations.catalog.domain.product.ProductSku;
import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogRuleViolation;
import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogText;
import dev.emilabs.brasea.operations.catalog.domain.shared.Money;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Cria produto com Idempotency-Key obrigatória. A chave é reivindicada no início da
 * transação; uma falha posterior faz rollback da reivindicação e não grava sucesso.
 * A repetição só acontece depois de nova autorização no Identity.
 */
@Component
public class CreateProduct {

  public static final String OPERATION = "CREATE_PRODUCT";

  public record Command(String name, String sku, UUID categoryId, String description, String amount, String currency) {}

  private final CatalogAccess access;
  private final ProductStore products;
  private final CategoryStore categories;
  private final CatalogAuditLog audit;
  private final CatalogIdempotency idempotency;

  public CreateProduct(
      CatalogAccess access, ProductStore products, CategoryStore categories, CatalogAuditLog audit,
      CatalogIdempotency idempotency) {
    this.access = access;
    this.products = products;
    this.categories = categories;
    this.audit = audit;
    this.idempotency = idempotency;
  }

  public Created<ProductView> execute(CatalogRequest request, String idempotencyKey, Command command) {
    String key = CatalogSupport.requireIdempotencyKey(idempotencyKey);
    return access.manage(request, tenant -> {
      ProductName name = new ProductName(command.name());
      ProductSku sku = new ProductSku(command.sku());
      if (command.categoryId() == null) {
        throw CatalogRuleViolation.product("Informe a categoria do produto.");
      }
      String description = CatalogText.description(command.description(), CatalogRuleViolation::product);
      Money price = Money.parse(command.amount(), command.currency());
      String hash = CatalogSupport.canonicalHash(
          OPERATION, name.value(), sku.value(), command.categoryId().toString(), description, price.plain(), price.currency());
      Instant now = access.now();
      var claim = idempotency.claim(tenant.organizationId(), tenant.profileId(), OPERATION, key, hash, now);
      if (claim instanceof CatalogIdempotency.Mismatch) {
        throw CatalogFailure.idempotencyConflict();
      }
      if (claim instanceof CatalogIdempotency.Replay replay) {
        ProductView view = products.view(tenant.organizationId(), replay.resourceId())
            .orElseThrow(CatalogFailure::idempotencyConflict);
        return new Created<>(view, true);
      }
      categories.find(tenant.organizationId(), command.categoryId())
          .orElseThrow(CatalogFailure::categoryNotFound)
          .requireAcceptsProducts();
      Product product = Product.create(
          UUID.randomUUID(), tenant.organizationId(), command.categoryId(), name, description, sku, price, now);
      products.insert(product);
      var fields = new LinkedHashSet<>(List.of("name", "sku", "categoryId", "basePrice", "status"));
      if (description != null) {
        fields.add("description");
      }
      audit.record(CatalogSupport.audit(tenant, "PRODUCT", product.id(), "PRODUCT_CREATED", fields, now));
      idempotency.complete(tenant.organizationId(), tenant.profileId(), OPERATION, key, product.id(), 201);
      return new Created<>(products.view(tenant.organizationId(), product.id()).orElseThrow(), false);
    });
  }
}
