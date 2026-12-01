package dev.emilabs.brasea.gateway.routing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPatternParser;

/** As rotas do catálogo publicam só o que o operations-service implementa, por método. */
class OperationsCatalogRouteTest {

  private static final String ORG = "/api/v1/operations/organizations/6f1c2f9e-4c55-4a4d-9d43-0b5b1a2f3c11";
  private static final String ID = "/0b6d1d7a-2a38-4f9e-9b0b-3e2f57a9c8d4";

  @Test
  void readRoutesCoverListItemAndSummaryOnly() {
    assertThat(matches(OperationsCatalogRoute.READ_PATHS, ORG + "/products")).isTrue();
    assertThat(matches(OperationsCatalogRoute.READ_PATHS, ORG + "/products" + ID)).isTrue();
    assertThat(matches(OperationsCatalogRoute.READ_PATHS, ORG + "/categories" + ID)).isTrue();
    assertThat(matches(OperationsCatalogRoute.READ_PATHS, ORG + "/catalog/summary")).isTrue();
    assertThat(matches(OperationsCatalogRoute.READ_PATHS, ORG + "/products" + ID + "/archive")).isFalse();
    assertThat(matches(OperationsCatalogRoute.READ_PATHS, ORG + "/orders")).isFalse();
    assertThat(matches(OperationsCatalogRoute.READ_PATHS, ORG + "/inventory")).isFalse();
  }

  @Test
  void writeRoutesAreExplicitAndDoNotOpenAProxy() {
    assertThat(matches(OperationsCatalogRoute.CREATE_AND_LIFECYCLE_PATHS, ORG + "/products")).isTrue();
    assertThat(matches(OperationsCatalogRoute.CREATE_AND_LIFECYCLE_PATHS, ORG + "/products" + ID + "/archive")).isTrue();
    assertThat(matches(OperationsCatalogRoute.CREATE_AND_LIFECYCLE_PATHS, ORG + "/categories" + ID + "/reactivate")).isTrue();
    assertThat(matches(OperationsCatalogRoute.CREATE_AND_LIFECYCLE_PATHS, ORG + "/products" + ID)).isFalse();
    assertThat(matches(OperationsCatalogRoute.CREATE_AND_LIFECYCLE_PATHS, ORG + "/products" + ID + "/delete")).isFalse();
    assertThat(matches(OperationsCatalogRoute.UPDATE_PATHS, ORG + "/products" + ID)).isTrue();
    assertThat(matches(OperationsCatalogRoute.UPDATE_PATHS, ORG + "/products")).isFalse();
    for (List<String> paths : List.of(
        OperationsCatalogRoute.READ_PATHS, OperationsCatalogRoute.CREATE_AND_LIFECYCLE_PATHS, OperationsCatalogRoute.UPDATE_PATHS)) {
      assertThat(matches(paths, "/api/v1/identity/internal/authorization")).isFalse();
      assertThat(matches(paths, "/api/v1/operations/organizations/x/products/y/z/w")).isFalse();
      assertThat(paths).noneMatch(path -> path.contains("**"));
    }
  }

  private static boolean matches(List<String> patterns, String path) {
    PathPatternParser parser = PathPatternParser.defaultInstance;
    return patterns.stream().anyMatch(pattern -> parser.parse(pattern).matches(PathContainer.parsePath(path)));
  }
}
