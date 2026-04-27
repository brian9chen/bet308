package oogasalad.view.authoring;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import oogasalad.model.authoring.macro.MacroAuthoringContext;
import oogasalad.model.authoring.macro.MacroIndexItem;
import oogasalad.view.authoring.macro.MacroParameterDialog;
import org.junit.jupiter.api.Test;

class MacroParameterDialogEmptyParamsTest {

  @Test
  void show_macroWithNoParameters_returnsEmptyMapWithoutDialog() {
    MacroIndexItem macro = new MacroIndexItem("Only file", "noop.json", null, List.of());

    Optional<Map<String, String>> result =
        MacroParameterDialog.show(null, macro, MacroAuthoringContext.empty());

    assertTrue(result.isPresent());
    assertTrue(result.get().isEmpty());
  }
}
