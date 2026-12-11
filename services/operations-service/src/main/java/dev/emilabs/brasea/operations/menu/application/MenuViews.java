package dev.emilabs.brasea.operations.menu.application;

import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuItemView;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuView;
import dev.emilabs.brasea.operations.menu.application.MenuModels.SectionView;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Agrupa os itens (já na ordem do cardápio) nas seções da unidade. */
public final class MenuViews {

  private MenuViews() {}

  public static MenuView of(UUID unitId, long version, List<MenuItemView> items) {
    Map<UUID, List<MenuItemView>> grouped = new LinkedHashMap<>();
    for (MenuItemView item : items) {
      grouped.computeIfAbsent(item.categoryId(), id -> new ArrayList<>()).add(item);
    }
    List<SectionView> sections = new ArrayList<>();
    for (List<MenuItemView> sectionItems : grouped.values()) {
      MenuItemView first = sectionItems.get(0);
      // Seção sem posição gravada (categoria nova no cardápio) vem depois das outras.
      int position = first.sectionPosition() == null ? sections.size() : first.sectionPosition();
      sections.add(new SectionView(first.categoryId(), first.categoryName(), position, List.copyOf(sectionItems)));
    }
    return new MenuView(unitId, version, List.copyOf(sections));
  }
}
