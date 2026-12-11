package dev.emilabs.brasea.operations.menu.adapter.out.persistence;

import dev.emilabs.brasea.operations.menu.application.MenuModels.AuditEntry;
import dev.emilabs.brasea.operations.menu.application.port.MenuPorts.MenuAuditLog;
import java.sql.Timestamp;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Auditoria na mesma transação da mudança. Só nomes de campos; nenhum token ou valor. */
@Repository
class JdbcMenuAuditLog implements MenuAuditLog {

  private final JdbcTemplate jdbc;

  JdbcMenuAuditLog(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void record(AuditEntry entry) {
    jdbc.update(connection -> {
      var statement = connection.prepareStatement("""
          insert into operations.menu_audit
            (id, organization_id, unit_id, actor_profile_id, entity_type, entity_id, action, changed_fields,
             correlation_id, occurred_at)
          values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
          """);
      statement.setObject(1, UUID.randomUUID());
      statement.setObject(2, entry.organizationId());
      statement.setObject(3, entry.unitId());
      statement.setObject(4, entry.actorProfileId());
      statement.setString(5, entry.entityType());
      statement.setObject(6, entry.entityId());
      statement.setString(7, entry.action());
      statement.setArray(8, connection.createArrayOf("text", entry.changedFields().stream().sorted().toArray()));
      String correlation = entry.correlationId();
      statement.setString(9, correlation != null && correlation.matches("[A-Za-z0-9-]{1,64}") ? correlation : null);
      statement.setTimestamp(10, Timestamp.from(entry.occurredAt()));
      return statement;
    });
  }
}
