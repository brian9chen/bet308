package oogasalad.model.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import oogasalad.model.authoring.macro.MacroIndexItem;
import oogasalad.model.authoring.macro.MacroSelection;
import org.junit.jupiter.api.Test;

class MacroSelectionTest {

  private static MacroIndexItem item(String file) {
    return new MacroIndexItem("label", file, null, List.of());
  }

  @Test
  void fullClasspath_ScopePathAndItemFile_FormsResourceUri() {
    MacroSelection sel = new MacroSelection("macros/phases", item("blackjack_setup.json"));
    assertEquals("/macros/phases/blackjack_setup.json", sel.fullClasspath());
  }

  @Test
  void constructor_NullScopePath_ThrowsNullPointerException() {
    assertThrows(NullPointerException.class, () -> new MacroSelection(null, item("x.json")));
  }

  @Test
  void constructor_NullItem_ThrowsNullPointerException() {
    assertThrows(NullPointerException.class, () -> new MacroSelection("macros/phases", null));
  }

  @Test
  void recordAccessors_AnyValidSelection_ExposeStoredValues() {
    MacroIndexItem indexItem = item("a.json");
    MacroSelection sel = new MacroSelection("macros/setup", indexItem);
    assertEquals("macros/setup", sel.scopePath());
    assertEquals(indexItem, sel.item());
  }
}
