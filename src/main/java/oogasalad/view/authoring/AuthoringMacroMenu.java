package oogasalad.view.authoring;

import java.util.List;
import java.util.function.Consumer;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import oogasalad.model.authoring.MacroIndexItem;
import oogasalad.model.authoring.MacroIndexLoader;
import oogasalad.model.authoring.MacroSelection;

/**
 * Builds a tab-scoped {@link MenuButton} from {@code macros/&lt;tab&gt;/index.json}. Only macros
 * registered for that folder appear (e.g. deck macros never appear on the Zones tab).
 */
public final class AuthoringMacroMenu {

  private AuthoringMacroMenu() {}

  /**
   * @param scopePath e.g. {@link oogasalad.model.authoring.MacroScopes#DECKS}
   * @param onPick invoked with scope and catalog item; use {@link MacroSelection#fullClasspath()} for
   *     the resource path
   */
  public static MenuButton create(String scopePath, Consumer<MacroSelection> onPick) {
    MenuButton menu = new MenuButton("Macros");
    menu.getStyleClass().addAll("action-btn", "authoring-toolbar-btn");
    List<MacroIndexItem> entries = MacroIndexLoader.load(scopePath);
    if (entries.isEmpty()) {
      MenuItem none = new MenuItem("(no macros yet)");
      none.setDisable(true);
      menu.getItems().add(none);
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
}
