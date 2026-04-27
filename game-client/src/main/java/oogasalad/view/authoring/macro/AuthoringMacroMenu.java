package oogasalad.view.authoring.macro;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import oogasalad.model.authoring.macro.MacroIndexItem;
import oogasalad.model.authoring.macro.MacroIndexLoader;
import oogasalad.model.authoring.macro.MacroSelection;

/**
 * Builds a tab-scoped {@link MenuButton} from {@code macros/&lt;tab&gt;/index.json}. Only macros
 * registered for that folder appear (e.g. deck macros never appear on the Zones tab).
 *
 * @author Andrew Li
 * @author Brian Chen
 */
public final class AuthoringMacroMenu {

  private AuthoringMacroMenu() {}

  /**
   * Creates a flat (ungrouped) macro menu.
   *
   * @param scopePath e.g. {@link oogasalad.model.authoring.macro.MacroScopes#DECKS}
   * @param onPick invoked with scope and catalog item; use {@link MacroSelection#fullClasspath()}
   *     for the resource path
   */
  public static MenuButton create(String scopePath, Consumer<MacroSelection> onPick) {
    MenuButton menu = new MenuButton("Macros");
    menu.getStyleClass().addAll("action-btn", "authoring-toolbar-btn");
    List<MacroIndexItem> entries = MacroIndexLoader.load(scopePath);
    if (entries.isEmpty()) {
      addEmptyPlaceholder(menu);
      return menu;
    }
    Consumer<MacroSelection> safe = onPick != null ? onPick : s -> {};
    for (MacroIndexItem e : entries) {
      MenuItem item = new MenuItem(e.label());
      MacroSelection sel = new MacroSelection(scopePath, e);
      item.setOnAction(ev -> safe.accept(sel));
      menu.getItems().add(item);
    }
    return menu;
  }

  /**
   * Creates a macro menu grouped by each item's {@link MacroIndexItem#game()} tag. Items sharing
   * the same game tag are placed under a bold header, separated from adjacent groups.
   *
   * @param scopePath e.g. {@link oogasalad.model.authoring.macro.MacroScopes#PHASES}
   * @param onPick callback for the selected macro
   */
  public static MenuButton createGrouped(String scopePath, Consumer<MacroSelection> onPick) {
    MenuButton menu = new MenuButton("Macros");
    menu.getStyleClass().addAll("action-btn", "authoring-toolbar-btn");
    List<MacroIndexItem> entries = MacroIndexLoader.load(scopePath);
    if (entries.isEmpty()) {
      addEmptyPlaceholder(menu);
      return menu;
    }
    Consumer<MacroSelection> safe = onPick != null ? onPick : s -> {};

    Map<String, List<MacroIndexItem>> groups = new LinkedHashMap<>();
    for (MacroIndexItem e : entries) {
      String key = e.game() != null ? e.game() : "Other";
      groups.computeIfAbsent(key, k -> new ArrayList<>()).add(e);
    }

    boolean first = true;
    for (Map.Entry<String, List<MacroIndexItem>> group : groups.entrySet()) {
      if (!first) {
        menu.getItems().add(new SeparatorMenuItem());
      }
      first = false;
      MenuItem heading = new MenuItem("— " + group.getKey() + " —");
      heading.setDisable(true);
      heading.setStyle("-fx-font-weight: bold;");
      menu.getItems().add(heading);
      for (MacroIndexItem e : group.getValue()) {
        MenuItem item = new MenuItem(e.label());
        MacroSelection sel = new MacroSelection(scopePath, e);
        item.setOnAction(ev -> safe.accept(sel));
        menu.getItems().add(item);
      }
    }
    return menu;
  }

  private static void addEmptyPlaceholder(MenuButton menu) {
    MenuItem none = new MenuItem("(no macros yet)");
    none.setDisable(true);
    menu.getItems().add(none);
  }
}
