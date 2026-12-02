package dev.emilabs.brasea.gateway.error;

import java.net.ConnectException;
import java.util.concurrent.TimeoutException;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBufferLimitException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebExceptionHandler;
import reactor.core.publisher.Mono;

@Component
@Order(-2)
public class ProblemDetailsExceptionHandler implements WebExceptionHandler {

  @Override
  public Mono<Void> handle(ServerWebExchange exchange, Throwable exception) {
    HttpStatus status = statusOf(exception);
    String code = codeOf(status);
    String title = titleOf(status);
    String detail = detailOf(status);
    return ProblemDetailsWriter.write(exchange, status, title, detail, code);
  }

  private static HttpStatus statusOf(Throwable exception) {
    Throwable current = exception;
    while (current != null) {
      if (current instanceof ResponseStatusException response) {
        return HttpStatus.resolve(response.getStatusCode().value()) == null
            ? HttpStatus.INTERNAL_SERVER_ERROR
            : HttpStatus.valueOf(response.getStatusCode().value());
      }
      if (current instanceof DataBufferLimitException) {
        return HttpStatus.PAYLOAD_TOO_LARGE;
      }
      if (current instanceof TimeoutException || current.getClass().getSimpleName().contains("Timeout")) {
        return HttpStatus.GATEWAY_TIMEOUT;
      }
      if (current instanceof ConnectException) {
        return HttpStatus.SERVICE_UNAVAILABLE;
      }
      current = current.getCause();
    }
    return HttpStatus.INTERNAL_SERVER_ERROR;
  }

  private static String codeOf(HttpStatus status) {
    return switch (status) {
      case BAD_REQUEST -> "BAD_REQUEST";
      case UNAUTHORIZED -> "UNAUTHORIZED";
      case FORBIDDEN -> "FORBIDDEN";
      case NOT_FOUND -> "NOT_FOUND";
      case METHOD_NOT_ALLOWED -> "METHOD_NOT_ALLOWED";
      case PAYLOAD_TOO_LARGE -> "PAYLOAD_TOO_LARGE";
      case GATEWAY_TIMEOUT -> "TIMEOUT";
      case SERVICE_UNAVAILABLE, BAD_GATEWAY -> "SERVICE_UNAVAILABLE";
      default -> "INTERNAL_ERROR";
    };
  }

  private static String titleOf(HttpStatus status) {
    return switch (status) {
      case BAD_REQUEST -> "Requisição inválida";
      case UNAUTHORIZED -> "Autenticação necessária";
      case FORBIDDEN -> "Acesso negado";
      case NOT_FOUND -> "Caminho não encontrado";
      case METHOD_NOT_ALLOWED -> "Método não permitido";
      case PAYLOAD_TOO_LARGE -> "Requisição excede o limite";
      case GATEWAY_TIMEOUT -> "Tempo esgotado";
      case SERVICE_UNAVAILABLE, BAD_GATEWAY -> "Serviço temporariamente indisponível";
      default -> "Erro interno";
    };
  }

  private static String detailOf(HttpStatus status) {
    return switch (status) {
      case GATEWAY_TIMEOUT -> "O serviço solicitado não respondeu no tempo configurado.";
      case SERVICE_UNAVAILABLE, BAD_GATEWAY -> "Não foi possível concluir a comunicação com o serviço solicitado.";
      case NOT_FOUND -> "Não há rota autorizada para este caminho.";
      case METHOD_NOT_ALLOWED -> "O método não é aceito nesta rota.";
      case PAYLOAD_TOO_LARGE -> "O tamanho da requisição excede o limite configurado.";
      case UNAUTHORIZED -> "Esta superfície exige autenticação.";
      case FORBIDDEN -> "O acesso a este caminho foi recusado.";
      default -> "A requisição não pôde ser concluída.";
    };
  }
}
