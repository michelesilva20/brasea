/**
 * Tipos compartilhados do catálogo. {@link dev.emilabs.brasea.operations.catalog.domain.shared.Money}
 * é publicado para o Menu (ENG-019): o preço da unidade usa a mesma regra do preço base (BRL,
 * 0,01 a 999.999,99, até duas casas, sem arredondamento), sem duplicá-la.
 */
@org.springframework.modulith.NamedInterface("money")
package dev.emilabs.brasea.operations.catalog.domain.shared;
