package dev.emilabs.brasea.identity.organization.domain;

public class IdempotencyConflictException extends RuntimeException {

  public IdempotencyConflictException() {
    super("A mesma chave de idempotência foi reutilizada com outro conteúdo.");
  }
}
