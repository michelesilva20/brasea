package dev.emilabs.brasea.gateway.correlation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CorrelationIdTest {

  @Test
  void rejectsControlCharactersSpacesAndExcessiveLength() {
    assertThat(CorrelationWebFilter.resolve("route-001")).isEqualTo("route-001");
    assertThat(CorrelationWebFilter.resolve("bad id")).matches("[0-9a-f-]{36}");
    assertThat(CorrelationWebFilter.resolve("bad\nid")).doesNotContain("\n").matches("[0-9a-f-]{36}");
    assertThat(CorrelationWebFilter.resolve("a".repeat(65))).matches("[0-9a-f-]{36}");
    assertThat(CorrelationWebFilter.resolve(null)).matches("[0-9a-f-]{36}");
  }
}
