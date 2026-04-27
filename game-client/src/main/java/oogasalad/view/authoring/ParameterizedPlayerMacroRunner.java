package oogasalad.view.authoring;

import com.google.gson.JsonSyntaxException;
import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import javafx.stage.Window;
import oogasalad.model.authoring.MacroAuthoringContext;
import oogasalad.model.authoring.MacroIndexItem;
import oogasalad.model.authoring.MacroSelection;
import oogasalad.model.authoring.MacroStepLoader;

/**
 * Runs parameterized player-tab macros backed by {@code *.recipe.json} files and {@link
 * PlayerRosterGenerator}.
 *
 * @author Andrew Li
 */
public final class ParameterizedPlayerMacroRunner {

  private static final String K_AIS_KEY = "kAis";

  private ParameterizedPlayerMacroRunner() {}

  /**
   * Prompts for parameters, loads the recipe, and generates a player roster.
   *
   * @param owner dialog owner; may be null
   * @return generated roster + template, or empty if cancelled or on error (alert shown)
   */
  public static Optional<PlayerRosterGenerator.PlayerMacroResult> load(
      MacroSelection selection, MacroAuthoringContext context, Window owner) {
    MacroIndexItem item = selection.item();
    try {
      if (item.parameters().isEmpty()) {
        MacroAlerts.showWarning("Macros",
            "This player macro has no parameters and is not supported yet.");
        return Optional.empty();
      }
      MacroAuthoringContext safeCtx = context != null ? context : MacroAuthoringContext.empty();
      Optional<Map<String, String>> answers = MacroParameterDialog.show(owner, item, safeCtx);
      if (answers.isEmpty()) {
        return Optional.empty();
      }
      int kAis = Integer.parseInt(answers.get().get(K_AIS_KEY));
      String recipeJson = MacroStepLoader.readClasspathText(selection.fullClasspath());
      return Optional.of(PlayerRosterGenerator.fromRecipe(recipeJson, kAis));
    } catch (IOException | JsonSyntaxException | NumberFormatException ex) {
      MacroAlerts.showError("Macro failed", ex);
      return Optional.empty();
    }
  }
}
