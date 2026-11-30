package dev.emilabs.brasea.identity.businessunit.domain;

public class BusinessUnitSuspendedException extends RuntimeException {

  public BusinessUnitSuspendedException() {
    super("A unidade suspensa não aceita esta operação.");
  }
}
