package dev.emilabs.brasea.operations.foundation.adapter.persistence;

import dev.emilabs.brasea.operations.foundation.application.TenantContextPort;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizedTenant;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class JdbcTenantContext implements TenantContextPort {

  private final JdbcTemplate jdbc;

  JdbcTenantContext(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void bind(AuthorizedTenant tenant) {
    local("brasea.organization_id", tenant.organizationId().toString());
    local("brasea.profile_id", tenant.profileId().toString());
    local("brasea.unit_id", tenant.unitId() == null ? "" : tenant.unitId().toString());
    local("brasea.permission", tenant.permission());
  }

  private void local(String name, String value) {
    jdbc.queryForObject("select set_config(?, ?, true)", String.class, name, value);
  }
}
