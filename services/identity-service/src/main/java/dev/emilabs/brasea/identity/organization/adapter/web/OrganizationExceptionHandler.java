package dev.emilabs.brasea.identity.organization.adapter.web;

import dev.emilabs.brasea.identity.businessunit.domain.BusinessUnitNotFoundException;
import dev.emilabs.brasea.identity.businessunit.domain.BusinessUnitSuspendedException;
import dev.emilabs.brasea.identity.businessunit.domain.InvalidBusinessUnitException;
import dev.emilabs.brasea.identity.infrastructure.security.ProblemJson;
import dev.emilabs.brasea.identity.infrastructure.web.CorrelationIdFilter;
import dev.emilabs.brasea.identity.membership.domain.DuplicateMembershipException;
import dev.emilabs.brasea.identity.membership.domain.InvalidMembershipException;
import dev.emilabs.brasea.identity.organization.application.BusinessUnitNotAuthorizedException;
import dev.emilabs.brasea.identity.organization.application.InvalidAuthorizationDecisionException;
import dev.emilabs.brasea.identity.organization.domain.IdempotencyConflictException;
import dev.emilabs.brasea.identity.organization.domain.InvalidOrganizationException;
import dev.emilabs.brasea.identity.organization.domain.MembershipAssignmentDisabledException;
import dev.emilabs.brasea.identity.organization.domain.OrganizationAccessDeniedException;
import dev.emilabs.brasea.identity.organization.domain.OrganizationCreationDisabledException;
import dev.emilabs.brasea.identity.organization.domain.OrganizationNotFoundException;
import dev.emilabs.brasea.identity.organization.domain.OrganizationSuspendedException;
import dev.emilabs.brasea.identity.organization.domain.OrganizationVersionConflictException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Order(0)
class OrganizationExceptionHandler {

  @ExceptionHandler(OrganizationNotFoundException.class)
  void organizationMissing(OrganizationNotFoundException exception, HttpServletRequest request, HttpServletResponse response)
      throws IOException {
    problem(request, response, 404, "Organização não encontrada.", exception.getMessage(), "ORGANIZATION_NOT_FOUND");
  }

  @ExceptionHandler(BusinessUnitNotFoundException.class)
  void unitMissing(BusinessUnitNotFoundException exception, HttpServletRequest request, HttpServletResponse response)
      throws IOException {
    problem(request, response, 404, "Unidade não encontrada.", exception.getMessage(), "BUSINESS_UNIT_NOT_FOUND");
  }

  @ExceptionHandler(OrganizationCreationDisabledException.class)
  void disabled(OrganizationCreationDisabledException exception, HttpServletRequest request, HttpServletResponse response)
      throws IOException {
    problem(request, response, 403, "Criação indisponível.", exception.getMessage(), "ORGANIZATION_CREATION_DISABLED");
  }

  @ExceptionHandler({OrganizationAccessDeniedException.class, OrganizationSuspendedException.class, BusinessUnitSuspendedException.class})
  void denied(RuntimeException exception, HttpServletRequest request, HttpServletResponse response) throws IOException {
    problem(request, response, 403, "Acesso negado.", exception.getMessage(), "ORGANIZATION_ACCESS_DENIED");
  }

  @ExceptionHandler(BusinessUnitNotAuthorizedException.class)
  void unitDenied(BusinessUnitNotAuthorizedException exception, HttpServletRequest request, HttpServletResponse response)
      throws IOException {
    problem(request, response, 403, "Unidade não autorizada.", exception.getMessage(), "BUSINESS_UNIT_NOT_AUTHORIZED");
  }

  @ExceptionHandler(InvalidAuthorizationDecisionException.class)
  void invalidDecision(InvalidAuthorizationDecisionException exception, HttpServletRequest request, HttpServletResponse response)
      throws IOException {
    problem(request, response, 400, "Contexto inválido.", exception.getMessage(), "TENANT_CONTEXT_REQUIRED");
  }

  @ExceptionHandler({InvalidOrganizationException.class, InvalidMembershipException.class})
  void invalidOrganization(RuntimeException exception, HttpServletRequest request, HttpServletResponse response) throws IOException {
    problem(request, response, 400, "Organização inválida.", exception.getMessage(), "ORGANIZATION_VALIDATION_FAILED");
  }

  @ExceptionHandler(InvalidBusinessUnitException.class)
  void invalidUnit(InvalidBusinessUnitException exception, HttpServletRequest request, HttpServletResponse response)
      throws IOException {
    problem(request, response, 400, "Unidade inválida.", exception.getMessage(), "BUSINESS_UNIT_VALIDATION_FAILED");
  }

  @ExceptionHandler({OrganizationVersionConflictException.class, MissingOrganizationVersionException.class})
  void conflict(RuntimeException exception, HttpServletRequest request, HttpServletResponse response) throws IOException {
    int status = exception instanceof MissingOrganizationVersionException ? 428 : 412;
    problem(request, response, status, "Conflito de versão.", "A versão enviada não corresponde ao recurso atual.", "VERSION_CONFLICT");
  }

  @ExceptionHandler(DuplicateMembershipException.class)
  void duplicate(DuplicateMembershipException exception, HttpServletRequest request, HttpServletResponse response) throws IOException {
    problem(request, response, 409, "Vínculo já existe.", exception.getMessage(), "MEMBERSHIP_CONFLICT");
  }

  @ExceptionHandler(MembershipAssignmentDisabledException.class)
  void assignmentDisabled(MembershipAssignmentDisabledException exception, HttpServletRequest request, HttpServletResponse response)
      throws IOException {
    problem(request, response, 403, "Associação indisponível.", exception.getMessage(), "MEMBERSHIP_ASSIGNMENT_DISABLED");
  }

  @ExceptionHandler(IdempotencyConflictException.class)
  void idempotency(IdempotencyConflictException exception, HttpServletRequest request, HttpServletResponse response)
      throws IOException {
    problem(request, response, 409, "Conflito de idempotência.", exception.getMessage(), "IDEMPOTENCY_CONFLICT");
  }

  private static void problem(
      HttpServletRequest request, HttpServletResponse response, int status, String title, String detail, String code)
      throws IOException {
    Object correlation = request.getAttribute(CorrelationIdFilter.HEADER);
    String id = correlation instanceof String text ? text : UUID.randomUUID().toString();
    response.setStatus(status);
    response.setCharacterEncoding("UTF-8");
    response.setContentType("application/problem+json");
    response.setHeader("Cache-Control", "no-store");
    response.setHeader(CorrelationIdFilter.HEADER, id);
    response.getWriter().write(ProblemJson.of(title, status, detail, request.getRequestURI(), id, code));
  }
}

class MissingOrganizationVersionException extends RuntimeException {}
