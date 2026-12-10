package dev.emilabs.brasea.gateway.routing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPatternParser;

/** As rotas de fichas técnicas publicam só o que o operations-service implementa, por método. */
class OperationsRecipeRouteTest {

  private static final String ORG = "/api/v1/operations/organizations/6f1c2f9e-4c55-4a4d-9d43-0b5b1a2f3c11";
  private static final String ID = "/0b6d1d7a-2a38-4f9e-9b0b-3e2f57a9c8d4";

  @Test
  void readRoutesCoverListSummaryRecipeAndVersionsOnly() {
    for (String path : List.of("/recipes", "/recipes/summary", "/recipes" + ID, "/recipes" + ID + "/versions",
        "/recipes" + ID + "/versions/3")) {
      assertThat(matches(OperationsRecipeRoute.READ_PATHS, ORG + path)).as(path).isTrue();
    }
    for (String outOfScope : List.of("/recipes" + ID + "/cost", "/recipes" + ID + "/versions/3/items", "/menu",
        "/recipes" + ID + "/draft/items", "/costs")) {
      assertThat(matches(OperationsRecipeRoute.READ_PATHS, ORG + outOfScope)).as(outOfScope).isFalse();
    }
  }

  @Test
  void writeRoutesAreExplicitPerMethod() {
    for (String path : List.of("/recipes", "/recipes" + ID + "/archive", "/recipes" + ID + "/restore",
        "/recipes" + ID + "/versions")) {
      assertThat(matches(OperationsRecipeRoute.POST_PATHS, ORG + path)).as(path).isTrue();
    }
    for (String outOfScope : List.of("/recipes" + ID, "/recipes" + ID + "/draft", "/recipes" + ID + "/versions/1",
        "/recipes" + ID + "/delete", "/recipes/summary/x")) {
      assertThat(matches(OperationsRecipeRoute.POST_PATHS, ORG + outOfScope)).as(outOfScope).isFalse();
    }
    assertThat(matches(OperationsRecipeRoute.PATCH_PATHS, ORG + "/recipes" + ID)).isTrue();
    assertThat(matches(OperationsRecipeRoute.PATCH_PATHS, ORG + "/recipes" + ID + "/versions/1")).isFalse();
    assertThat(matches(OperationsRecipeRoute.PUT_PATHS, ORG + "/recipes" + ID + "/draft")).isTrue();
    assertThat(matches(OperationsRecipeRoute.PUT_PATHS, ORG + "/recipes" + ID)).isFalse();
    for (List<String> paths : List.of(OperationsRecipeRoute.READ_PATHS, OperationsRecipeRoute.POST_PATHS,
        OperationsRecipeRoute.PATCH_PATHS, OperationsRecipeRoute.PUT_PATHS)) {
      assertThat(matches(paths, "/api/v1/identity/internal/authorization")).isFalse();
      assertThat(matches(paths, ORG + "/ingredients")).as("recipe routes do not reach ingredients").isFalse();
      assertThat(matches(paths, ORG + "/products")).as("recipe routes do not reach the catalog").isFalse();
      assertThat(matches(paths, ORG + "/inventory/movements")).isFalse();
      assertThat(paths).noneMatch(path -> path.contains("**"));
    }
  }

  private static boolean matches(List<String> patterns, String path) {
    PathPatternParser parser = PathPatternParser.defaultInstance;
    return patterns.stream().anyMatch(pattern -> parser.parse(pattern).matches(PathContainer.parsePath(path)));
  }
}
