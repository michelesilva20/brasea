package dev.emilabs.brasea.gateway.error;

import dev.emilabs.brasea.gateway.correlation.CorrelationWebFilter;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

public final class ProblemDetailsWriter {

  private ProblemDetailsWriter() {}

  public static Mono<Void> write(ServerWebExchange exchange, HttpStatus status, String title, String detail, String code) {
    var response = exchange.getResponse();
    if (response.isCommitted()) {
      return Mono.empty();
    }
    String correlationId = CorrelationWebFilter.read(exchange);
    response.setStatusCode(status);
    response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
    response.getHeaders().set("Cache-Control", "no-store");
    response.getHeaders().set(CorrelationWebFilter.HEADER, correlationId);
    byte[] body = json(title, status.value(), detail, exchange.getRequest().getPath().value(), correlationId, code)
        .getBytes(StandardCharsets.UTF_8);
    DataBuffer buffer = response.bufferFactory().wrap(body);
    return response.writeWith(Mono.just(buffer));
  }

  private static String json(String title, int status, String detail, String instance, String correlationId, String code) {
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
    return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", "").replace("\n", "");
  }
}
