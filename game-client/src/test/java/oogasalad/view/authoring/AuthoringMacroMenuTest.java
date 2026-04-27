package oogasalad.view.authoring;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import oogasalad.model.authoring.macro.MacroScopes;
import oogasalad.model.authoring.macro.MacroSelection;
import oogasalad.view.authoring.macro.AuthoringMacroMenu;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class AuthoringMacroMenuTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
    }
  }

  @Test
  void create_missingMacroIndex_addsDisabledPlaceholder() {
    MenuButton menu = AuthoringMacroMenu.create("macros/nonexistent_scope_xyz", s -> {});
    assertFalse(menu.getItems().isEmpty());
    MenuItem first = menu.getItems().getFirst();
    assertTrue(first.isDisable());
    assertTrue(first.getText().toLowerCase().contains("no macros"));
  }

  @Test
  void create_nullCallback_doesNotThrowWhenBuildingMenu() {
    MenuButton menu = AuthoringMacroMenu.create(MacroScopes.DECKS, null);
    assertFalse(menu.getItems().isEmpty());
  }

  @Test
  void create_decksScope_hasSelectableMacroItems() {
    AtomicReference<MacroSelection> picked = new AtomicReference<>();
    MenuButton menu = AuthoringMacroMenu.create(MacroScopes.DECKS, picked::set);
    long enabled =
        menu.getItems().stream().filter(mi -> !mi.isDisable()).count();
    assertTrue(enabled >= 1, "expected at least one enabled deck macro item");
  }
}
