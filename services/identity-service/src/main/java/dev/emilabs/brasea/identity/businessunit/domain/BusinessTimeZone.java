package dev.emilabs.brasea.identity.businessunit.domain;

import java.time.DateTimeException;
import java.time.ZoneId;

public record BusinessTimeZone(ZoneId value) {

  public BusinessTimeZone(String raw) {
    this(parse(raw));
  }

  public BusinessTimeZone {
    if (value == null) {
      throw new InvalidBusinessUnitException("O fuso horário da unidade é obrigatório.");
    }
    String id = value.getId();
    if (id.startsWith("+") || id.startsWith("-")) {
      throw new InvalidBusinessUnitException("O fuso horário precisa ser um identificador IANA, não um deslocamento fixo.");
    }
  }

  public String id() {
    return value.getId();
  }

  private static ZoneId parse(String raw) {
    if (raw == null || raw.isBlank()) {
      throw new InvalidBusinessUnitException("O fuso horário da unidade é obrigatório.");
    }
    try {
      return ZoneId.of(raw.trim());
    } catch (DateTimeException exception) {
      throw new InvalidBusinessUnitException("O fuso horário não é um identificador IANA válido.");
    }
  }
}
