package dev.emilabs.brasea.operations.costing.adapter.out.persistence;

import dev.emilabs.brasea.operations.costing.application.port.CostPorts.CostIdempotency;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Reivindicação durável da chave (tabela própria do módulo). Duas requisições simultâneas com
 * a mesma chave: a segunda espera o índice único; se a primeira confirmar, vira repetição; se
 * desfizer, a segunda assume a chave. Retenção indefinida nesta missão.
 */
@Repository
class JdbcCostIdempotency implements CostIdempotency {

  private final NamedParameterJdbcTemplate jdbc;

  JdbcCostIdempotency(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Claim claim(UUID organizationId, UUID actorProfileId, String operation, String key, String requestHash, Instant now) {
    var params = key(organizationId, actorProfileId, operation, key)
        .addValue("hash", requestHash)
        .addValue("created", Timestamp.from(now));
    int inserted = jdbc.update("""
        insert into operations.costing_idempotency
          (organization_id, actor_profile_id, operation, idempotency_key, request_hash, created_at)
        values (:org, :actor, :operation, :key, :hash, :created)
        on conflict do nothing
        """, params);
    if (inserted == 1) {
      return new Claimed();
    }
    return jdbc.query("""
        select request_hash, resource_id, resource_number from operations.costing_idempotency
         where organization_id = :org and actor_profile_id = :actor and operation = :operation and idempotency_key = :key
        """, params, (rs, row) -> {
          UUID resource = rs.getObject("resource_id", UUID.class);
          return requestHash.equals(rs.getString("request_hash")) && resource != null
              ? (Claim) new Replay(resource, rs.getInt("resource_number"))
              : new Mismatch();
        }).stream().findFirst().orElse(new Mismatch());
  }

  @Override
  public void complete(UUID organizationId, UUID actorProfileId, String operation, String key, UUID ingredientId, int number) {
    jdbc.update("""
        update operations.costing_idempotency
           set resource_id = :resource, resource_number = :number, response_status = 201
         where organization_id = :org and actor_profile_id = :actor and operation = :operation and idempotency_key = :key
        """, key(organizationId, actorProfileId, operation, key).addValue("resource", ingredientId).addValue("number", number));
  }

  private static MapSqlParameterSource key(UUID organizationId, UUID actorProfileId, String operation, String key) {
    return new MapSqlParameterSource("org", organizationId)
        .addValue("actor", actorProfileId)
        .addValue("operation", operation)
        .addValue("key", key);
  }
}
