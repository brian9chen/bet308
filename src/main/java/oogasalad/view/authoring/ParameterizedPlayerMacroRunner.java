package oogasalad.view.authoring;

import java.util.Map;
import java.util.Optional;
import javafx.scene.control.Alert;
import javafx.stage.Window;
import oogasalad.model.authoring.MacroAuthoringContext;
import oogasalad.model.authoring.MacroIndexItem;
import oogasalad.model.authoring.MacroSelection;
import oogasalad.model.authoring.MacroStepLoader;

/**
 * Runs parameterized player-tab macros backed by {@code *.recipe.json} files and {@link
 * PlayerRosterGenerator}.
 */
public final class ParameterizedPlayerMacroRunner {

  private ParameterizedPlayerMacroRunner() {}

  /**
   * @param owner dialog owner; may be null
   * @return generated roster + template, or empty if cancelled or on error (alert shown)
   */
  public static Optional<PlayerRosterGenerator.PlayerMacroResult> load(
      MacroSelection selection, MacroAuthoringContext context, Window owner) {
    MacroIndexItem item = selection.item();
    try {
      if (item.parameters().isEmpty()) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle("Macros");
        alert.setHeaderText(null);
        alert.setContentText("This player macro has no parameters and is not supported yet.");
        alert.showAndWait();
        return Optional.empty();
      }
      Optional<Map<String, String>> answers =
          MacroParameterDialog.show(owner, item, context != null ? context : MacroAuthoringContext.empty());
      if (answers.isEmpty()) {
        return Optional.empty();
      }
      int kAis = Integer.parseInt(answers.get().get("kAis"));
      String recipeJson = MacroStepLoader.readClasspathText(selection.fullClasspath());
      return Optional.of(PlayerRosterGenerator.fromRecipe(recipeJson, kAis));
    } catch (Exception ex) {
      Alert alert = new Alert(Alert.AlertType.ERROR);
      alert.setTitle("Macro failed");
      alert.setHeaderText(null);
      alert.setContentText(ex.getMessage() != null ? ex.getMessage() : ex.toString());
      alert.showAndWait();
      return Optional.empty();
    }
  }
}
