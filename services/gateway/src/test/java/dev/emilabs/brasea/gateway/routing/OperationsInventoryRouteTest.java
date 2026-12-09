package dev.emilabs.brasea.gateway.routing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPatternParser;

/** As rotas de estoque publicam só o que o operations-service implementa, por método. */
class OperationsInventoryRouteTest {

  private static final String ORG = "/api/v1/operations/organizations/6f1c2f9e-4c55-4a4d-9d43-0b5b1a2f3c11";
  private static final String ID = "/0b6d1d7a-2a38-4f9e-9b0b-3e2f57a9c8d4";

  @Test
  void readRoutesCoverBalancesSummaryAndHistoryOnly() {
    for (String path : List.of("/inventory/balances", "/inventory/balances" + ID, "/inventory/summary", "/inventory/movements")) {
      assertThat(matches(OperationsInventoryRoute.READ_PATHS, ORG + path)).as(path).isTrue();
    }
    for (String outOfScope : List.of("/inventory", "/inventory/movements" + ID, "/inventory/lots", "/inventory/transfers",
        "/inventory/reservations", "/inventory/costs", "/inventory/balances" + ID + "/history", "/stock", "/recipes")) {
      assertThat(matches(OperationsInventoryRoute.READ_PATHS, ORG + outOfScope)).as(outOfScope).isFalse();
    }
  }

  @Test
  void writeRoutesRecordAndReverseOnly() {
    assertThat(matches(OperationsInventoryRoute.MOVEMENT_PATHS, ORG + "/inventory/movements")).isTrue();
    assertThat(matches(OperationsInventoryRoute.MOVEMENT_PATHS, ORG + "/inventory/movements" + ID + "/reverse")).isTrue();
    for (String outOfScope : List.of("/inventory/movements" + ID, "/inventory/balances", "/inventory/balances" + ID,
        "/inventory/movements" + ID + "/delete", "/inventory/transfers", "/inventory/consumption")) {
      assertThat(matches(OperationsInventoryRoute.MOVEMENT_PATHS, ORG + outOfScope)).as(outOfScope).isFalse();
    }
    for (List<String> paths : List.of(OperationsInventoryRoute.READ_PATHS, OperationsInventoryRoute.MOVEMENT_PATHS)) {
      assertThat(matches(paths, "/api/v1/identity/internal/authorization")).isFalse();
      assertThat(matches(paths, ORG + "/ingredients")).as("inventory routes do not reach ingredients").isFalse();
      assertThat(matches(paths, ORG + "/products")).as("inventory routes do not reach the catalog").isFalse();
      assertThat(matches(paths, "/api/v1/operations/organizations/x/inventory/y/z/w/v")).isFalse();
      assertThat(paths).noneMatch(path -> path.contains("**"));
    }
  }

  private static boolean matches(List<String> patterns, String path) {
    PathPatternParser parser = PathPatternParser.defaultInstance;
    return patterns.stream().anyMatch(pattern -> parser.parse(pattern).matches(PathContainer.parsePath(path)));
  }
}
