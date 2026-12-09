package dev.emilabs.brasea.gateway.routing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPatternParser;

/** As rotas de ingredientes publicam só o que o operations-service implementa, por método. */
class OperationsIngredientRouteTest {

  private static final String ORG = "/api/v1/operations/organizations/6f1c2f9e-4c55-4a4d-9d43-0b5b1a2f3c11";
  private static final String ID = "/0b6d1d7a-2a38-4f9e-9b0b-3e2f57a9c8d4";

  @Test
  void readRoutesCoverListItemAndSummaryOnly() {
    assertThat(matches(OperationsIngredientRoute.READ_PATHS, ORG + "/ingredients")).isTrue();
    assertThat(matches(OperationsIngredientRoute.READ_PATHS, ORG + "/ingredients/summary")).isTrue();
    assertThat(matches(OperationsIngredientRoute.READ_PATHS, ORG + "/ingredients" + ID)).isTrue();
    assertThat(matches(OperationsIngredientRoute.READ_PATHS, ORG + "/ingredient-categories")).isTrue();
    assertThat(matches(OperationsIngredientRoute.READ_PATHS, ORG + "/ingredient-categories" + ID)).isTrue();
    assertThat(matches(OperationsIngredientRoute.READ_PATHS, ORG + "/ingredients" + ID + "/archive")).isFalse();
    for (String outOfScope : List.of("/inventory", "/stock", "/recipes", "/suppliers", "/ingredients" + ID + "/stock",
        "/ingredients" + ID + "/conversions", "/units")) {
      assertThat(matches(OperationsIngredientRoute.READ_PATHS, ORG + outOfScope)).as(outOfScope).isFalse();
    }
  }

  @Test
  void writeRoutesAreExplicitAndDoNotOpenAProxy() {
    assertThat(matches(OperationsIngredientRoute.CREATE_AND_LIFECYCLE_PATHS, ORG + "/ingredients")).isTrue();
    assertThat(matches(OperationsIngredientRoute.CREATE_AND_LIFECYCLE_PATHS, ORG + "/ingredients" + ID + "/archive")).isTrue();
    assertThat(matches(OperationsIngredientRoute.CREATE_AND_LIFECYCLE_PATHS, ORG + "/ingredients" + ID + "/reactivate")).isTrue();
    assertThat(matches(OperationsIngredientRoute.CREATE_AND_LIFECYCLE_PATHS, ORG + "/ingredient-categories" + ID + "/archive"))
        .isTrue();
    assertThat(matches(OperationsIngredientRoute.CREATE_AND_LIFECYCLE_PATHS, ORG + "/ingredients" + ID)).isFalse();
    assertThat(matches(OperationsIngredientRoute.CREATE_AND_LIFECYCLE_PATHS, ORG + "/ingredients/summary")).isFalse();
    assertThat(matches(OperationsIngredientRoute.CREATE_AND_LIFECYCLE_PATHS, ORG + "/ingredients" + ID + "/delete")).isFalse();
    assertThat(matches(OperationsIngredientRoute.UPDATE_PATHS, ORG + "/ingredients" + ID)).isTrue();
    assertThat(matches(OperationsIngredientRoute.UPDATE_PATHS, ORG + "/ingredient-categories" + ID)).isTrue();
    assertThat(matches(OperationsIngredientRoute.UPDATE_PATHS, ORG + "/ingredients")).isFalse();
    for (List<String> paths : List.of(OperationsIngredientRoute.READ_PATHS,
        OperationsIngredientRoute.CREATE_AND_LIFECYCLE_PATHS, OperationsIngredientRoute.UPDATE_PATHS)) {
      assertThat(matches(paths, "/api/v1/identity/internal/authorization")).isFalse();
      assertThat(matches(paths, ORG + "/products")).as("ingredient routes do not reach the catalog").isFalse();
      assertThat(matches(paths, "/api/v1/operations/organizations/x/ingredients/y/z/w")).isFalse();
      assertThat(paths).noneMatch(path -> path.contains("**"));
    }
  }

  private static boolean matches(List<String> patterns, String path) {
    PathPatternParser parser = PathPatternParser.defaultInstance;
    return patterns.stream().anyMatch(pattern -> parser.parse(pattern).matches(PathContainer.parsePath(path)));
  }
}
