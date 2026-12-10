package dev.emilabs.brasea.operations.recipes.adapter.out.persistence;

import dev.emilabs.brasea.operations.recipes.application.RecipeModels.AuditEntry;
import dev.emilabs.brasea.operations.recipes.application.port.RecipePorts.RecipeAuditLog;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Auditoria na mesma transação da mudança. Só nomes de campos; nenhum token ou payload. */
@Repository
class JdbcRecipeAuditLog implements RecipeAuditLog {

  private final JdbcTemplate jdbc;

  JdbcRecipeAuditLog(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void record(AuditEntry entry) {
    jdbc.update(connection -> {
      var statement = connection.prepareStatement("""
          insert into operations.recipe_audit
            (id, organization_id, actor_profile_id, entity_type, entity_id, action, changed_fields, version_number,
             correlation_id, occurred_at)
          values (?, ?, ?, 'RECIPE', ?, ?, ?, ?, ?, ?)
          """);
      statement.setObject(1, UUID.randomUUID());
      statement.setObject(2, entry.organizationId());
      statement.setObject(3, entry.actorProfileId());
      statement.setObject(4, entry.recipeId());
      statement.setString(5, entry.action());
      statement.setArray(6, connection.createArrayOf("text", entry.changedFields().toArray()));
      if (entry.versionNumber() == null) {
        statement.setNull(7, Types.INTEGER);
      } else {
        statement.setInt(7, entry.versionNumber());
      }
      String correlation = entry.correlationId();
      statement.setString(8, correlation != null && correlation.matches("[A-Za-z0-9-]{1,64}") ? correlation : null);
      statement.setTimestamp(9, Timestamp.from(entry.occurredAt()));
      return statement;
    });
  }
}
