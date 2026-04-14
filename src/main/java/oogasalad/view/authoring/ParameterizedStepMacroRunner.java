package oogasalad.view.authoring;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import javafx.scene.control.Alert;
import javafx.stage.Window;
import oogasalad.model.authoring.MacroAuthoringContext;
import oogasalad.model.authoring.MacroIndexItem;
import oogasalad.model.authoring.MacroSelection;
import oogasalad.model.authoring.MacroStepLoader;
import oogasalad.model.authoring.MacroTemplateSubstitutor;
import oogasalad.model.authoring.Step;

/**
 * Loads phase (step-list) macros: static JSON or template JSON with {@code ${parameter}} placeholders
 * resolved via {@link MacroParameterDialog} and {@link MacroAuthoringContext}.
 */
public final class ParameterizedStepMacroRunner {

  private ParameterizedStepMacroRunner() {}

  /**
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
      Optional<Map<String, String>> answers =
          MacroParameterDialog.show(owner, item, context);
      if (answers.isEmpty()) {
        return Optional.empty();
      }
      String raw = MacroStepLoader.readClasspathText(selection.fullClasspath());
      String json = MacroTemplateSubstitutor.substitute(raw, answers.get());
      return Optional.of(MacroStepLoader.loadStepsFromJson(json));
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
