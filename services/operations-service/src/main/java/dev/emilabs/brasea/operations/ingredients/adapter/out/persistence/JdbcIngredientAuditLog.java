package dev.emilabs.brasea.operations.ingredients.adapter.out.persistence;

import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.AuditEntry;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientAuditLog;
import java.sql.Timestamp;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Auditoria na mesma transação da mudança. Só nomes de campos; nenhum token ou payload. */
@Repository
class JdbcIngredientAuditLog implements IngredientAuditLog {

  private final JdbcTemplate jdbc;

  JdbcIngredientAuditLog(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void record(AuditEntry entry) {
    jdbc.update(connection -> {
      var statement = connection.prepareStatement("""
          insert into operations.ingredient_audit
            (id, organization_id, actor_profile_id, entity_type, entity_id, action, changed_fields, correlation_id, occurred_at)
          values (?, ?, ?, ?, ?, ?, ?, ?, ?)
          """);
      statement.setObject(1, UUID.randomUUID());
      statement.setObject(2, entry.organizationId());
      statement.setObject(3, entry.actorProfileId());
      statement.setString(4, entry.entityType());
      statement.setObject(5, entry.entityId());
      statement.setString(6, entry.action());
      statement.setArray(7, connection.createArrayOf("text", entry.changedFields().toArray()));
      String correlation = entry.correlationId();
      statement.setString(8, correlation != null && correlation.matches("[A-Za-z0-9-]{1,64}") ? correlation : null);
      statement.setTimestamp(9, Timestamp.from(entry.occurredAt()));
      return statement;
    });
  }
}
