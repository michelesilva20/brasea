package dev.emilabs.brasea.gateway.routing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPatternParser;

/** As rotas de custo publicam só o que o operations-service implementa, por método. */
class OperationsCostRouteTest {

  private static final String ORG = "/api/v1/operations/organizations/6f1c2f9e-4c55-4a4d-9d43-0b5b1a2f3c11";
  private static final String ID = "/0b6d1d7a-2a38-4f9e-9b0b-3e2f57a9c8d4";

  @Test
  void readRoutesCoverIngredientAndRecipeCostsOnly() {
    for (String path : List.of("/ingredient-costs", "/ingredient-costs/summary", "/ingredient-costs" + ID + "/entries",
        "/recipe-costs", "/recipe-costs" + ID)) {
      assertThat(matches(OperationsCostRoute.READ_PATHS, ORG + path)).as(path).isTrue();
    }
    for (String outOfScope : List.of("/ingredient-costs" + ID, "/ingredient-costs" + ID + "/entries/1",
        "/recipe-costs" + ID + "/items", "/recipes", "/ingredients", "/products", "/costs", "/menu")) {
      assertThat(matches(OperationsCostRoute.READ_PATHS, ORG + outOfScope)).as(outOfScope).isFalse();
    }
  }

  @Test
  void onlyRecordingACostIsWritable() {
    assertThat(matches(OperationsCostRoute.POST_PATHS, ORG + "/ingredient-costs" + ID + "/entries")).isTrue();
    for (String outOfScope : List.of("/ingredient-costs", "/ingredient-costs/summary", "/recipe-costs", "/recipe-costs" + ID,
        "/ingredient-costs" + ID + "/entries/1", "/ingredients")) {
      assertThat(matches(OperationsCostRoute.POST_PATHS, ORG + outOfScope)).as(outOfScope).isFalse();
    }
    for (List<String> paths : List.of(OperationsCostRoute.READ_PATHS, OperationsCostRoute.POST_PATHS)) {
      assertThat(matches(paths, "/api/v1/identity/internal/authorization")).isFalse();
      assertThat(paths).noneMatch(path -> path.contains("**"));
    }
  }

  private static boolean matches(List<String> patterns, String path) {
    PathPatternParser parser = PathPatternParser.defaultInstance;
    return patterns.stream().anyMatch(pattern -> parser.parse(pattern).matches(PathContainer.parsePath(path)));
  }
}
