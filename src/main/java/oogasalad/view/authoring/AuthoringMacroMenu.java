package oogasalad.view.authoring;

import java.util.List;
import java.util.function.Consumer;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import oogasalad.model.authoring.MacroIndexEntry;
import oogasalad.model.authoring.MacroIndexLoader;

/**
 * Builds a tab-scoped {@link MenuButton} from {@code macros/&lt;tab&gt;/index.json}. Only macros
 * registered for that folder appear (e.g. deck macros never appear on the Zones tab).
 */
public final class AuthoringMacroMenu {

  private AuthoringMacroMenu() {}

  /**
   * @param scopePath e.g. {@link oogasalad.model.authoring.MacroScopes#DECKS}
   * @param onPickClasspath full classpath to the macro JSON, e.g. {@code "/macros/decks/x.json"}
   */
  public static MenuButton create(String scopePath, Consumer<String> onPickClasspath) {
    MenuButton menu = new MenuButton("Macros");
    menu.getStyleClass().addAll("action-btn", "authoring-toolbar-btn");
    List<MacroIndexEntry> entries = MacroIndexLoader.load(scopePath);
    if (entries.isEmpty()) {
      MenuItem none = new MenuItem("(no macros yet)");
      none.setDisable(true);
      menu.getItems().add(none);
      return menu;
    }
    Consumer<String> safe = onPickClasspath != null ? onPickClasspath : s -> {};
    for (MacroIndexEntry e : entries) {
      MenuItem item = new MenuItem(e.label());
      String fullPath = "/" + scopePath + "/" + e.file();
      item.setOnAction(ev -> safe.accept(fullPath));
      menu.getItems().add(item);
    }
    return menu;
  }
}
