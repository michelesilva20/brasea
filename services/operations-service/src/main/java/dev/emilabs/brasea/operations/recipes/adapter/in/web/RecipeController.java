package dev.emilabs.brasea.operations.recipes.adapter.in.web;

import dev.emilabs.brasea.operations.recipes.adapter.in.web.RecipeHttp.PageBody;
import dev.emilabs.brasea.operations.recipes.adapter.in.web.RecipeHttp.RecipeBody;
import dev.emilabs.brasea.operations.recipes.adapter.in.web.RecipeHttp.RecipeListBody;
import dev.emilabs.brasea.operations.recipes.adapter.in.web.RecipeHttp.VersionBody;
import dev.emilabs.brasea.operations.recipes.adapter.in.web.RecipeHttp.VersionListBody;
import dev.emilabs.brasea.operations.recipes.application.RecipeFailure;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.ProductLink;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeQuery;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeSort;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeSummary;
import dev.emilabs.brasea.operations.recipes.application.usecase.ChangeRecipeStatus;
import dev.emilabs.brasea.operations.recipes.application.usecase.CreateRecipe;
import dev.emilabs.brasea.operations.recipes.application.usecase.PublishRecipeVersion;
import dev.emilabs.brasea.operations.recipes.application.usecase.QueryRecipes;
import dev.emilabs.brasea.operations.recipes.application.usecase.SaveRecipeDraft;
import dev.emilabs.brasea.operations.recipes.application.usecase.UpdateRecipe;
import dev.emilabs.brasea.operations.recipes.domain.Recipe;
import dev.emilabs.brasea.operations.recipes.domain.RecipeRuleViolation;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/operations/organizations/{organizationId}/recipes")
class RecipeController {

  private static final Set<String> CREATE_FIELDS = Set.of("name", "description", "productId");
  private static final Set<String> UPDATE_FIELDS = Set.of("name", "description", "productId");
  private static final Set<String> DRAFT_FIELDS = Set.of("yield", "items", "steps", "notes");

  private final QueryRecipes query;
  private final CreateRecipe create;
  private final UpdateRecipe update;
  private final ChangeRecipeStatus status;
  private final SaveRecipeDraft draft;
  private final PublishRecipeVersion publish;

  RecipeController(
      QueryRecipes query, CreateRecipe create, UpdateRecipe update, ChangeRecipeStatus status, SaveRecipeDraft draft,
      PublishRecipeVersion publish) {
    this.query = query;
    this.create = create;
    this.update = update;
    this.status = status;
    this.draft = draft;
    this.publish = publish;
  }

  @GetMapping
  ResponseEntity<PageBody<RecipeListBody>> list(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @RequestParam(required = false) String unitId,
      @RequestParam(required = false) String page,
      @RequestParam(required = false) String size,
      @RequestParam(required = false) String search,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String product,
      @RequestParam(required = false) String productId,
      @RequestParam(required = false) String sort,
      HttpServletRequest http) {
    var request = RecipeHttp.request(jwt, organizationId, unitId, http);
    String[] order = RecipeHttp.sort(sort);
    RecipeSort field = switch (order[0]) {
      case "name" -> RecipeSort.NAME;
      case "updatedAt" -> RecipeSort.UPDATED_AT;
      case "createdAt" -> RecipeSort.CREATED_AT;
      default -> throw RecipeFailure.invalidQuery("Campo de ordenação não permitido.");
    };
    ProductLink link;
    if (product == null || product.isBlank()) {
      link = null;
    } else if ("LINKED".equals(product)) {
      link = ProductLink.LINKED;
    } else if ("UNLINKED".equals(product)) {
      link = ProductLink.UNLINKED;
    } else {
      throw RecipeFailure.invalidQuery("Filtro de produto aceita LINKED ou UNLINKED.");
    }
    var recipeQuery = new RecipeQuery(RecipeHttp.page(page), RecipeHttp.size(size), RecipeHttp.search(search),
        RecipeHttp.status(status), link, RecipeHttp.filterUuid(productId, "de produto"), field, RecipeHttp.direction(order));
    return RecipeHttp.ok(PageBody.of(query.list(request, recipeQuery), RecipeListBody::of), null);
  }

  @GetMapping("/summary")
  ResponseEntity<Map<String, Object>> summary(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @RequestParam(required = false) String unitId,
      HttpServletRequest http) {
    RecipeSummary result = query.summary(RecipeHttp.request(jwt, organizationId, unitId, http));
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("activeRecipes", result.activeRecipes());
    body.put("archivedRecipes", result.archivedRecipes());
    body.put("publishedRecipes", result.publishedRecipes());
    body.put("activeWithoutProduct", result.activeWithoutProduct());
    body.put("activeProductsWithoutRecipe", result.activeProductsWithoutRecipe());
    body.put("unpublishedChanges", result.unpublishedChanges());
    return RecipeHttp.ok(body, null);
  }

  @PostMapping
  ResponseEntity<RecipeBody> create(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
      @RequestBody(required = false) Map<String, Object> body,
      HttpServletRequest http) {
    var request = RecipeHttp.request(jwt, organizationId, unitId, http);
    RecipeHttp.onlyFields(body, CREATE_FIELDS);
    var created = create.execute(request, idempotencyKey, new CreateRecipe.Command(
        RecipeHttp.text(body, "name"), RecipeHttp.text(body, "description"), RecipeHttp.uuid(body, "productId")));
    return RecipeHttp.created(RecipeBody.of(created.resource()), created.recipeVersion(), created.replayed());
  }

  @GetMapping("/{recipeId}")
  ResponseEntity<RecipeBody> read(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String recipeId,
      @RequestParam(required = false) String unitId,
      HttpServletRequest http) {
    var view = query.get(RecipeHttp.request(jwt, organizationId, unitId, http), RecipeHttp.recipeId(recipeId));
    return RecipeHttp.ok(RecipeBody.of(view), view.version());
  }

  @PatchMapping("/{recipeId}")
  ResponseEntity<RecipeBody> patch(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String recipeId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "If-Match", required = false) String ifMatch,
      @RequestBody(required = false) Map<String, Object> body,
      HttpServletRequest http) {
    var request = RecipeHttp.request(jwt, organizationId, unitId, http);
    Long version = RecipeHttp.version(ifMatch);
    RecipeHttp.onlyFields(body, UPDATE_FIELDS);
    if (body.containsKey("name") && body.get("name") == null) {
      throw RecipeRuleViolation.validation("O nome da ficha técnica não pode ser removido.");
    }
    var view = update.execute(request, RecipeHttp.recipeId(recipeId), version, new Recipe.Changes(
        RecipeHttp.text(body, "name"),
        body.containsKey("description"), RecipeHttp.text(body, "description"),
        body.containsKey("productId"), RecipeHttp.uuid(body, "productId")));
    return RecipeHttp.ok(RecipeBody.of(view), view.version());
  }

  @PostMapping("/{recipeId}/archive")
  ResponseEntity<RecipeBody> archive(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String recipeId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "If-Match", required = false) String ifMatch,
      HttpServletRequest http) {
    var view = status.archive(RecipeHttp.request(jwt, organizationId, unitId, http), RecipeHttp.recipeId(recipeId),
        RecipeHttp.version(ifMatch));
    return RecipeHttp.ok(RecipeBody.of(view), view.version());
  }

  @PostMapping("/{recipeId}/restore")
  ResponseEntity<RecipeBody> restore(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String recipeId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "If-Match", required = false) String ifMatch,
      HttpServletRequest http) {
    var view = status.restore(RecipeHttp.request(jwt, organizationId, unitId, http), RecipeHttp.recipeId(recipeId),
        RecipeHttp.version(ifMatch));
    return RecipeHttp.ok(RecipeBody.of(view), view.version());
  }

  @PutMapping("/{recipeId}/draft")
  ResponseEntity<RecipeBody> saveDraft(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String recipeId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "If-Match", required = false) String ifMatch,
      @RequestBody(required = false) Map<String, Object> body,
      HttpServletRequest http) {
    var request = RecipeHttp.request(jwt, organizationId, unitId, http);
    Long version = RecipeHttp.version(ifMatch);
    RecipeHttp.onlyFields(body, DRAFT_FIELDS);
    if (!body.containsKey("yield")) {
      throw RecipeRuleViolation.validation("Informe o rendimento (ou null).");
    }
    String yieldQuantity = null;
    String yieldUnit = null;
    if (body.get("yield") != null) {
      Map<String, Object> yield = RecipeHttp.object(body.get("yield"), "yield", Set.of("quantity", "unit"));
      yieldQuantity = RecipeHttp.text(yield, "quantity");
      yieldUnit = RecipeHttp.text(yield, "unit");
      if (yieldQuantity == null || yieldUnit == null) {
        throw RecipeRuleViolation.validation("Informe a quantidade e a unidade do rendimento.");
      }
    }
    var view = draft.execute(request, RecipeHttp.recipeId(recipeId), version, new SaveRecipeDraft.Command(
        yieldQuantity, yieldUnit, RecipeHttp.items(body), RecipeHttp.steps(body), RecipeHttp.text(body, "notes")));
    return RecipeHttp.ok(RecipeBody.of(view), view.version());
  }

  @GetMapping("/{recipeId}/versions")
  ResponseEntity<PageBody<VersionListBody>> versions(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String recipeId,
      @RequestParam(required = false) String unitId,
      @RequestParam(required = false) String page,
      @RequestParam(required = false) String size,
      HttpServletRequest http) {
    var request = RecipeHttp.request(jwt, organizationId, unitId, http);
    var result = query.versions(request, RecipeHttp.recipeId(recipeId), RecipeHttp.page(page), RecipeHttp.size(size));
    return RecipeHttp.ok(PageBody.of(result, VersionListBody::of), null);
  }

  @PostMapping("/{recipeId}/versions")
  ResponseEntity<VersionBody> publish(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String recipeId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
      @RequestHeader(value = "If-Match", required = false) String ifMatch,
      HttpServletRequest http) {
    var request = RecipeHttp.request(jwt, organizationId, unitId, http);
    var created = publish.execute(request, RecipeHttp.recipeId(recipeId), idempotencyKey, RecipeHttp.version(ifMatch));
    return RecipeHttp.created(VersionBody.of(created.resource()), created.recipeVersion(), created.replayed());
  }

  @GetMapping("/{recipeId}/versions/{versionNumber}")
  ResponseEntity<VersionBody> version(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String recipeId,
      @PathVariable String versionNumber,
      @RequestParam(required = false) String unitId,
      HttpServletRequest http) {
    var request = RecipeHttp.request(jwt, organizationId, unitId, http);
    var view = query.version(request, RecipeHttp.recipeId(recipeId), RecipeHttp.versionNumber(versionNumber));
    return RecipeHttp.ok(VersionBody.of(view), null);
  }
}
