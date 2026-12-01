package dev.emilabs.brasea.operations.catalog.adapter.out.persistence;

/** Escapa curingas de LIKE. O termo sempre segue como parâmetro, nunca concatenado no SQL. */
final class CatalogSearch {

  private CatalogSearch() {}

  static String escapeLike(String value) {
    return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }
}
