package dev.emilabs.brasea.operations.recipes.application.usecase;

import dev.emilabs.brasea.operations.recipes.application.RecipeAccess;
import dev.emilabs.brasea.operations.recipes.application.RecipeFailure;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.Page;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeListView;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeQuery;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeRequest;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeSummary;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeView;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.VersionListView;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.VersionView;
import dev.emilabs.brasea.operations.recipes.application.port.RecipePorts.RecipeStore;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Consultas de fichas técnicas e versões. Todas exigem recipes.read. */
@Component
public class QueryRecipes {

  private final RecipeAccess access;
  private final RecipeStore recipes;

  public QueryRecipes(RecipeAccess access, RecipeStore recipes) {
    this.access = access;
    this.recipes = recipes;
  }

  public Page<RecipeListView> list(RecipeRequest request, RecipeQuery query) {
    return access.read(request, tenant -> recipes.list(tenant.organizationId(), query));
  }

  public RecipeView get(RecipeRequest request, UUID recipeId) {
    return access.read(request, tenant ->
        recipes.view(tenant.organizationId(), recipeId).orElseThrow(RecipeFailure::recipeNotFound));
  }

  public RecipeSummary summary(RecipeRequest request) {
    return access.read(request, tenant -> recipes.summary(tenant.organizationId()));
  }

  public Page<VersionListView> versions(RecipeRequest request, UUID recipeId, int page, int size) {
    return access.read(request, tenant -> {
      recipes.find(tenant.organizationId(), recipeId).orElseThrow(RecipeFailure::recipeNotFound);
      return recipes.versions(tenant.organizationId(), recipeId, page, size);
    });
  }

  public VersionView version(RecipeRequest request, UUID recipeId, int number) {
    return access.read(request, tenant -> {
      recipes.find(tenant.organizationId(), recipeId).orElseThrow(RecipeFailure::recipeNotFound);
      return recipes.version(tenant.organizationId(), recipeId, number).orElseThrow(RecipeFailure::versionNotFound);
    });
  }
}
