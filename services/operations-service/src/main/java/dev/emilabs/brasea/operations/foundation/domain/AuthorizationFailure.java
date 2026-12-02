package dev.emilabs.brasea.operations.foundation.domain;

public final class AuthorizationFailure extends RuntimeException {

  private final int status;
  private final String code;

  private AuthorizationFailure(int status, String code, String detail) {
    super(detail);
    this.status = status;
    this.code = code;
  }

  public int status() {
    return status;
  }

  public String code() {
    return code;
  }

  public static AuthorizationFailure contextRequired() {
    return new AuthorizationFailure(400, "TENANT_CONTEXT_REQUIRED", "Informe a organização da operação.");
  }

  public static AuthorizationFailure contextInvalid() {
    return new AuthorizationFailure(400, "TENANT_CONTEXT_INVALID", "O contexto informado não é válido.");
  }

  public static AuthorizationFailure denied() {
    return new AuthorizationFailure(403, "ACCESS_DENIED", "A operação não foi autorizada.");
  }

  public static AuthorizationFailure unit() {
    return new AuthorizationFailure(403, "BUSINESS_UNIT_NOT_AUTHORIZED", "A unidade não está autorizada para esta operação.");
  }

  public static AuthorizationFailure unavailable() {
    return new AuthorizationFailure(503, "IDENTITY_UNAVAILABLE", "A autorização empresarial não pôde ser confirmada.");
  }

  public static AuthorizationFailure timeout() {
    return new AuthorizationFailure(504, "AUTHORIZATION_TIMEOUT", "A autorização empresarial não respondeu a tempo.");
  }
}
