package dev.emilabs.brasea.operations.ingredients.adapter.out.persistence;

import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientIdempotency;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Reivindicação durável da chave (tabela própria do módulo). Duas requisições simultâneas com
 * a mesma chave: a segunda espera o índice único da primeira; se a primeira confirmar, vira
 * repetição; se fizer rollback, a segunda assume a chave. Retenção indefinida nesta missão.
 */
@Repository
class JdbcIngredientIdempotency implements IngredientIdempotency {

  private final NamedParameterJdbcTemplate jdbc;

  JdbcIngredientIdempotency(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Claim claim(UUID organizationId, UUID actorProfileId, String operation, String key, String requestHash, Instant now) {
    MapSqlParameterSource params = key(organizationId, actorProfileId, operation, key)
        .addValue("hash", requestHash)
        .addValue("created", Timestamp.from(now));
    int inserted = jdbc.update("""
        insert into operations.ingredient_idempotency
          (organization_id, actor_profile_id, operation, idempotency_key, request_hash, created_at)
        values (:org, :actor, :operation, :key, :hash, :created)
        on conflict do nothing
        """, params);
    if (inserted == 1) {
      return new Claimed();
    }
    return jdbc.query("""
        select request_hash, resource_id from operations.ingredient_idempotency
         where organization_id = :org and actor_profile_id = :actor and operation = :operation and idempotency_key = :key
        """, params, (rs, row) -> {
          String hash = rs.getString("request_hash");
          UUID resource = rs.getObject("resource_id", UUID.class);
          if (!requestHash.equals(hash) || resource == null) {
            return (Claim) new Mismatch();
          }
          return (Claim) new Replay(resource);
        }).stream().findFirst().orElse(new Mismatch());
  }

  @Override
  public void complete(UUID organizationId, UUID actorProfileId, String operation, String key, UUID resourceId, int status) {
    jdbc.update("""
        update operations.ingredient_idempotency set resource_id = :resource, response_status = :status
         where organization_id = :org and actor_profile_id = :actor and operation = :operation and idempotency_key = :key
        """, key(organizationId, actorProfileId, operation, key).addValue("resource", resourceId).addValue("status", status));
  }

  private static MapSqlParameterSource key(UUID organizationId, UUID actorProfileId, String operation, String key) {
    return new MapSqlParameterSource("org", organizationId)
        .addValue("actor", actorProfileId)
        .addValue("operation", operation)
        .addValue("key", key);
  }
}
