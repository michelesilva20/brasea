package dev.emilabs.brasea.operations.foundation.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Hash canônico (SHA-256) de uma requisição idempotente: operação e campos já normalizados,
 * com prefixo de tamanho por campo (sem ambiguidade de separador). O formato "v1" é o mesmo
 * gravado pela ENG-014; mudá-lo invalidaria repetições já registradas.
 */
public final class RequestFingerprint {

  private RequestFingerprint() {}

  public static String of(String operation, String... fields) {
    StringBuilder canonical = new StringBuilder("v1:").append(operation);
    for (String field : fields) {
      if (field == null) {
        canonical.append("|-");
      } else {
        canonical.append('|').append(field.length()).append(':').append(field);
      }
    }
    try {
      byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.toString().getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 indisponível.", exception);
    }
  }
}
