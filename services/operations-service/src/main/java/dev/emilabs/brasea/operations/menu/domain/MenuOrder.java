package dev.emilabs.brasea.operations.menu.domain;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Nova ordem do cardápio. Precisa trazer todas as seções visíveis, cada uma com todos os seus
 * itens visíveis, sem repetir nem faltar nenhum: a ordem nunca descarta item por omissão.
 */
public record MenuOrder(List<Section> sections) {

  public static final int MAX_SECTIONS = 200;
  public static final int MAX_ITEMS = 500;

  public record Section(UUID categoryId, List<UUID> itemIds) {}

  public MenuOrder {
    if (sections == null) {
      throw MenuRuleViolation.invalidOrder("Informe as seções do cardápio.");
    }
    if (sections.size() > MAX_SECTIONS) {
      throw MenuRuleViolation.invalidOrder("O cardápio aceita até " + MAX_SECTIONS + " seções.");
    }
    sections = List.copyOf(sections);
  }

  /**
   * Confere a ordem contra a estrutura visível atual (categoria → itens).
   *
   * @param current seções visíveis e seus itens, em qualquer ordem
   */
  public void requireMatches(Map<UUID, Set<UUID>> current) {
    Set<UUID> seenSections = new HashSet<>();
    Set<UUID> seenItems = new HashSet<>();
    for (Section section : sections) {
      if (section == null || section.categoryId() == null || section.itemIds() == null) {
        throw MenuRuleViolation.invalidOrder("Cada seção precisa de categoria e itens.");
      }
      if (!seenSections.add(section.categoryId())) {
        throw MenuRuleViolation.invalidOrder("Uma seção apareceu mais de uma vez.");
      }
      if (section.itemIds().size() > MAX_ITEMS) {
        throw MenuRuleViolation.invalidOrder("Uma seção aceita até " + MAX_ITEMS + " itens.");
      }
      Set<UUID> expected = current.get(section.categoryId());
      if (expected == null) {
        throw MenuRuleViolation.invalidOrder("A ordem traz uma seção que não está no cardápio.");
      }
      for (UUID item : section.itemIds()) {
        if (item == null || !seenItems.add(item)) {
          throw MenuRuleViolation.invalidOrder("Um item apareceu mais de uma vez.");
        }
        if (!expected.contains(item)) {
          throw MenuRuleViolation.invalidOrder("A ordem traz um item fora da sua seção.");
        }
      }
      if (section.itemIds().size() != expected.size()) {
        throw MenuRuleViolation.invalidOrder("A ordem precisa trazer todos os itens de cada seção.");
      }
    }
    if (seenSections.size() != current.size()) {
      throw MenuRuleViolation.invalidOrder("A ordem precisa trazer todas as seções do cardápio.");
    }
  }

  /** Posições a gravar: seção → índice; item → índice dentro da seção. */
  public Map<UUID, Integer> sectionPositions() {
    Map<UUID, Integer> positions = new LinkedHashMap<>();
    for (int i = 0; i < sections.size(); i++) {
      positions.put(sections.get(i).categoryId(), i);
    }
    return positions;
  }

  public Map<UUID, Integer> itemPositions() {
    Map<UUID, Integer> positions = new LinkedHashMap<>();
    for (Section section : sections) {
      List<UUID> items = new ArrayList<>(section.itemIds());
      for (int i = 0; i < items.size(); i++) {
        positions.put(items.get(i), i);
      }
    }
    return positions;
  }
}
