package dev.emilabs.brasea.gateway.routing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPatternParser;

/** As rotas do cardápio publicam só o que o operations-service implementa, por método. */
class OperationsMenuRouteTest {

  private static final String ORG = "/api/v1/operations/organizations/6f1c2f9e-4c55-4a4d-9d43-0b5b1a2f3c11";
  private static final String MENU = ORG + "/units/3a7d1c2b-9e8f-4a6b-8c1d-2e3f4a5b6c7d/menu";
  private static final String ID = "/0b6d1d7a-2a38-4f9e-9b0b-3e2f57a9c8d4";

  @Test
  void readRoutesCoverTheMenuSummaryCandidatesAndPlacementsOnly() {
    for (String path : List.of(MENU, MENU + "/summary", MENU + "/candidates", ORG + "/menu-placements")) {
      assertThat(matches(OperationsMenuRoute.READ_PATHS, path)).as(path).isTrue();
    }
    for (String outOfScope : List.of(MENU + "/items", MENU + "/items" + ID, MENU + "/order", ORG + "/menu",
        ORG + "/units", ORG + "/units" + ID, ORG + "/menu-placements" + ID, MENU + "/audit")) {
      assertThat(matches(OperationsMenuRoute.READ_PATHS, outOfScope)).as(outOfScope).isFalse();
    }
  }

  @Test
  void writesAreExplicitPerMethod() {
    for (String path : List.of(MENU + "/items", MENU + "/items" + ID + "/pause", MENU + "/items" + ID + "/resume",
        MENU + "/items" + ID + "/remove")) {
      assertThat(matches(OperationsMenuRoute.POST_PATHS, path)).as(path).isTrue();
    }
    assertThat(matches(OperationsMenuRoute.POST_PATHS, MENU + "/order")).isFalse();
    assertThat(matches(OperationsMenuRoute.POST_PATHS, MENU + "/items" + ID)).isFalse();
    assertThat(matches(OperationsMenuRoute.PATCH_PATHS, MENU + "/items" + ID)).isTrue();
    assertThat(matches(OperationsMenuRoute.PATCH_PATHS, MENU + "/items")).isFalse();
    assertThat(matches(OperationsMenuRoute.PUT_PATHS, MENU + "/order")).isTrue();
    assertThat(matches(OperationsMenuRoute.PUT_PATHS, MENU)).isFalse();
    for (List<String> paths : List.of(OperationsMenuRoute.READ_PATHS, OperationsMenuRoute.POST_PATHS,
        OperationsMenuRoute.PATCH_PATHS, OperationsMenuRoute.PUT_PATHS)) {
      assertThat(matches(paths, "/api/v1/identity/internal/authorization")).isFalse();
      assertThat(paths).noneMatch(path -> path.contains("**"));
    }
  }

  @Test
  void menuItemCostIsAReadOnlyCostRoute() {
    assertThat(matches(OperationsCostRoute.READ_PATHS, ORG + "/menu-item-costs")).isTrue();
    assertThat(matches(OperationsCostRoute.POST_PATHS, ORG + "/menu-item-costs")).isFalse();
    assertThat(matches(OperationsCostRoute.READ_PATHS, ORG + "/menu-item-costs" + ID)).isFalse();
  }

  private static boolean matches(List<String> patterns, String path) {
    PathPatternParser parser = PathPatternParser.defaultInstance;
    return patterns.stream().anyMatch(pattern -> parser.parse(pattern).matches(PathContainer.parsePath(path)));
  }
}
