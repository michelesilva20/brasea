package dev.emilabs.brasea.identity.infrastructure.security;

final class ProblemJson {

  private ProblemJson() {}

  static String of(String title, int status, String detail, String instance, String correlationId, String code) {
    return "{"
        + "\"type\":\"about:blank\","
        + "\"title\":\"" + escape(title) + "\","
        + "\"status\":" + status + ","
        + "\"detail\":\"" + escape(detail) + "\","
        + "\"instance\":\"" + escape(instance) + "\","
        + "\"correlationId\":\"" + escape(correlationId) + "\","
        + "\"code\":\"" + escape(code) + "\""
        + "}";
  }

  private static String escape(String value) {
    if (value == null) {
      return "";
    }
    return value
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\r", "")
        .replace("\n", "");
  }
}
