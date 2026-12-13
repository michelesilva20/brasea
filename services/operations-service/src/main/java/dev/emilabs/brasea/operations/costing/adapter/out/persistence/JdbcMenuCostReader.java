package dev.emilabs.brasea.operations.costing.adapter.out.persistence;

import dev.emilabs.brasea.operations.costing.application.CostModels.MenuItemCostHead;
import dev.emilabs.brasea.operations.costing.application.port.CostPorts.MenuCostReader;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Itens visíveis do cardápio da unidade (ENG-019) com a ficha ativa e publicada do produto. Só
 * SELECT, no mesmo banco e transação; a regra de visibilidade e de preço efetivo é a mesma do
 * módulo Menu, repetida aqui em SQL para Costing não depender do código do cardápio.
 */
@Repository
class JdbcMenuCostReader implements MenuCostReader {

  private final NamedParameterJdbcTemplate jdbc;

  JdbcMenuCostReader(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public List<MenuItemCostHead> menuItems(UUID organizationId, UUID unitId) {
    return jdbc.query("""
        select mi.id, mi.product_id, p.name as product_name,
               coalesce(mi.unit_price_amount, p.base_price_amount) as effective_price,
               r.id as recipe_id, v.yield_quantity, v.yield_unit
          from operations.menu_items mi
          join operations.products p on p.id = mi.product_id and p.organization_id = mi.organization_id
          join operations.product_categories c on c.id = p.category_id and c.organization_id = p.organization_id
          left join operations.menu_sections s
            on s.organization_id = mi.organization_id and s.unit_id = mi.unit_id and s.category_id = p.category_id
          left join operations.recipes r
            on r.organization_id = p.organization_id and r.product_id = p.id and r.status = 'ACTIVE'
           and r.current_version is not null
          left join operations.recipe_versions v
            on v.organization_id = r.organization_id and v.recipe_id = r.id and v.number = r.current_version
         where mi.organization_id = :org and mi.unit_id = :unit
           and not mi.removed and p.status = 'ACTIVE' and c.status = 'ACTIVE'
         order by s.position nulls last, c.name_key, c.id, mi.position, lower(p.name), mi.id
        """, new MapSqlParameterSource("org", organizationId).addValue("unit", unitId), (rs, row) -> new MenuItemCostHead(
            rs.getObject("id", UUID.class),
            rs.getObject("product_id", UUID.class),
            rs.getString("product_name"),
            rs.getBigDecimal("effective_price"),
            rs.getObject("recipe_id", UUID.class),
            rs.getBigDecimal("yield_quantity"),
            rs.getString("yield_unit")));
  }
}
