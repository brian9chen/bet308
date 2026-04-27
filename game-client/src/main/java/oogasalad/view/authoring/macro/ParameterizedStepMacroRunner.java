package oogasalad.view.authoring.macro;

import com.google.gson.JsonSyntaxException;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javafx.stage.Window;
import oogasalad.model.authoring.macro.MacroAuthoringContext;
import oogasalad.model.authoring.macro.MacroIndexItem;
import oogasalad.model.authoring.macro.MacroSelection;
import oogasalad.model.authoring.macro.MacroStepLoader;
import oogasalad.model.authoring.macro.MacroTemplateSubstitutor;
import oogasalad.model.authoring.Step;

/**
 * Loads phase (step-list) macros: static JSON or template JSON with {@code ${parameter}}
 * placeholders resolved via {@link MacroParameterDialog} and {@link MacroAuthoringContext}.
 *
 * @author Andrew Li
 * @author Brian Chen
 */
public final class ParameterizedStepMacroRunner {

  private ParameterizedStepMacroRunner() {}

  /**
   * Prompts for parameters (if any), substitutes placeholders, and parses the resulting steps.
   *
   * @param owner window for the parameter dialog; may be null
   * @return steps to insert, or empty if the user cancelled or an error was shown
   */
  public static Optional<List<Step>> load(
      MacroSelection selection, MacroAuthoringContext context, Window owner) {
    MacroIndexItem item = selection.item();
    try {
      if (item.parameters().isEmpty()) {
        return Optional.of(MacroStepLoader.load(selection.fullClasspath()));
      }
      Optional<Map<String, String>> answers = MacroParameterDialog.show(owner, item, context);
      if (answers.isEmpty()) {
        return Optional.empty();
      }
      String raw = MacroStepLoader.readClasspathText(selection.fullClasspath());
      String json = MacroTemplateSubstitutor.substitute(raw, answers.get());
      return Optional.of(MacroStepLoader.loadStepsFromJson(json));
    } catch (IOException | JsonSyntaxException ex) {
      MacroAlerts.showError("Macro failed", ex);
      return Optional.empty();
    }
  }
}
