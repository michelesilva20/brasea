package dev.emilabs.brasea.gateway.correlation;

import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import io.micrometer.context.ContextRegistry;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Hooks;
import reactor.core.publisher.Mono;
import reactor.util.context.Context;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationWebFilter implements WebFilter {

  public static final String HEADER = "X-Correlation-Id";
  public static final String ATTRIBUTE = "brasea.correlationId";

  private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9-]{1,64}");
  private static final List<String> RESERVED = List.of(
      "X-Organization-Id",
      "X-Unit-Id",
      "X-User-Id",
      // Credencial interna Operations → Identity. Nunca é aceita do navegador.
      "Brasea-Actor-Token",
      "Authorization",
      "Cookie",
      "Forwarded",
      "X-Forwarded-For",
      "X-Forwarded-Host",
      "X-Forwarded-Proto",
      "X-Forwarded-Prefix",
      "X-Forwarded-Port");

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
    String correlationId = resolve(exchange.getRequest().getHeaders().getFirst(HEADER));
    var request = exchange.getRequest().mutate().headers(headers -> {
      RESERVED.forEach(headers::remove);
      headers.set(HEADER, correlationId);
    }).build();
    var response = exchange.getResponse();
    response.getHeaders().set(HEADER, correlationId);
    response.beforeCommit(() -> {
      response.getHeaders().set(HEADER, correlationId);
      return Mono.empty();
    });
    var mutated = exchange.mutate().request(request).build();
    mutated.getAttributes().put(ATTRIBUTE, correlationId);
    return chain.filter(mutated).contextWrite(Context.of(ATTRIBUTE, correlationId));
  }

  static String resolve(String incoming) {
    return incoming != null && SAFE_ID.matcher(incoming).matches()
        ? incoming
        : UUID.randomUUID().toString();
  }

  public static String read(ServerWebExchange exchange) {
    Object value = exchange.getAttribute(ATTRIBUTE);
    return value instanceof String id && SAFE_ID.matcher(id).matches() ? id : UUID.randomUUID().toString();
  }

  static {
    Hooks.enableAutomaticContextPropagation();
    ContextRegistry.getInstance().registerThreadLocalAccessor(
        ATTRIBUTE,
        () -> MDC.get("correlationId"),
        value -> MDC.put("correlationId", value),
        () -> MDC.remove("correlationId"));
  }
}
