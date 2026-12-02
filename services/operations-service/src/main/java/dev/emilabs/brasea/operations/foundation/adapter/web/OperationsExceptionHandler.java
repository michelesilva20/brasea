package dev.emilabs.brasea.operations.foundation.adapter.web;

import dev.emilabs.brasea.operations.foundation.domain.AuthorizationFailure;
import dev.emilabs.brasea.operations.foundation.security.ProblemJson;
import dev.emilabs.brasea.operations.foundation.web.CorrelationIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
@Order(0)
class OperationsExceptionHandler {

  @ExceptionHandler(AuthorizationFailure.class)
  void failed(AuthorizationFailure failure, HttpServletRequest request, HttpServletResponse response) throws IOException {
    write(request, response, failure.status(), failure.getMessage(), failure.code());
  }

  @ExceptionHandler(MissingServletRequestParameterException.class)
  void missing(HttpServletRequest request, HttpServletResponse response) throws IOException {
    write(request, response, 400, "Informe a organização da operação.", "TENANT_CONTEXT_REQUIRED");
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  void invalid(HttpServletRequest request, HttpServletResponse response) throws IOException {
    write(request, response, 400, "O contexto informado não é válido.", "TENANT_CONTEXT_INVALID");
  }

  private static void write(HttpServletRequest request, HttpServletResponse response, int status, String detail, String code)
      throws IOException {
    String correlation = response.getHeader(CorrelationIdFilter.HEADER);
    if (correlation == null || correlation.isBlank()) {
      correlation = UUID.randomUUID().toString();
      response.setHeader(CorrelationIdFilter.HEADER, correlation);
    }
    response.setStatus(status);
    response.setCharacterEncoding("UTF-8");
    response.setContentType("application/problem+json");
    response.setHeader("Cache-Control", "no-store");
    response.getWriter().write(ProblemJson.of(detail, status, detail, request.getRequestURI(), correlation, code));
  }
}
