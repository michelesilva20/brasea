package dev.emilabs.brasea.identity.organization.adapter.persistence;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class TenantContext {

  private final JdbcTemplate jdbc;

  TenantContext(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  void apply(UUID profileId, boolean bootstrap) {
    jdbc.queryForObject("select set_config('brasea.profile_id', ?, true)", String.class, profileId.toString());
    jdbc.queryForObject(
        "select set_config('brasea.bootstrap', ?, true)", String.class, bootstrap ? "organization" : "");
    jdbc.queryForObject("select set_config('brasea.member_admin', '', true)", String.class);
    jdbc.queryForObject("select set_config('brasea.member_read', '', true)", String.class);
  }

  void applyMemberReader(UUID profileId, UUID organizationId) {
    apply(profileId, false);
    jdbc.queryForObject("select set_config('brasea.member_read', ?, true)", String.class, organizationId.toString());
  }

  void applyMemberAdmin(UUID profileId, UUID organizationId) {
    applyMemberReader(profileId, organizationId);
    jdbc.queryForObject("select set_config('brasea.member_admin', ?, true)", String.class, organizationId.toString());
  }
}
