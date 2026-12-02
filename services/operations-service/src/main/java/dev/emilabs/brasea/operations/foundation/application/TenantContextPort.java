package dev.emilabs.brasea.operations.foundation.application;

import dev.emilabs.brasea.operations.foundation.domain.AuthorizedTenant;

public interface TenantContextPort {

  void bind(AuthorizedTenant tenant);
}
