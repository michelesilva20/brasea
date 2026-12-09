package dev.emilabs.brasea.operations.inventory.adapter.in.web;

import dev.emilabs.brasea.operations.foundation.security.ProblemJson;
import dev.emilabs.brasea.operations.foundation.web.CorrelationIdFilter;
import dev.emilabs.brasea.operations.inventory.application.InventoryFailure;
import dev.emilabs.brasea.operations.inventory.domain.InventoryRuleViolation;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Problem Details (RFC 9457) de estoque. Não expõe SQL nem dados de outro tenant ou unidade. */
@RestControllerAdvice(assignableTypes = InventoryController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class InventoryExceptionHandler {

  @ExceptionHandler(InventoryFailure.class)
  void failure(InventoryFailure failure, HttpServletRequest request, HttpServletResponse response) throws IOException {
    write(request, response, failure.status(), failure.getMessage(), failure.code());
  }

  @ExceptionHandler(InventoryRuleViolation.class)
  void violation(InventoryRuleViolation violation, HttpServletRequest request, HttpServletResponse response)
      throws IOException {
    write(request, response, violation.conflict() ? 409 : 400, violation.getMessage(), violation.code());
  }

  @ExceptionHandler({HttpMessageNotReadableException.class, HttpMediaTypeNotSupportedException.class})
  void unreadable(HttpServletRequest request, HttpServletResponse response) throws IOException {
    write(request, response, 400, "O corpo da requisição não é um JSON válido.", "MALFORMED_REQUEST");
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
