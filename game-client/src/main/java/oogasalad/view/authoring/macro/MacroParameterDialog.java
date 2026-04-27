package oogasalad.view.authoring.macro;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.ResourceBundle;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;
import oogasalad.model.authoring.macro.MacroAuthoringContext;
import oogasalad.model.authoring.macro.MacroIndexItem;
import oogasalad.model.authoring.macro.MacroParameterSpec;
import oogasalad.model.authoring.macro.MacroParameterType;

/**
 * Collects parameter values for a parameterized macro using the current {@link
 * MacroAuthoringContext}. Reusable for phase macros and future tab-specific macros that declare
 * {@code parameters} in {@code index.json}.
 *
 * @author Andrew Li
 * @author Brian Chen
 */
public final class MacroParameterDialog {

  private MacroParameterDialog() {}

  /**
   * @return resolved key → value strings for substitution, or empty if the user cancels
   */
  public static Optional<Map<String, String>> show(
      Window owner, MacroIndexItem macro, MacroAuthoringContext ctx) {
    return show(owner, macro, ctx, ResourceBundle.getBundle("i18n.English"));
  }

  public static Optional<Map<String, String>> show(
      Window owner, MacroIndexItem macro, MacroAuthoringContext ctx, ResourceBundle uiText) {
    if (macro.parameters().isEmpty()) {
      return Optional.of(Map.of());
    }
    MacroAuthoringContext safe = ctx != null ? ctx : MacroAuthoringContext.empty();

    Dialog<Map<String, String>> dialog = new Dialog<>();
    dialog.setTitle(uiText.getString("authoring.macro.parameters.title"));
    dialog.setHeaderText(macro.label());
    DialogPane pane = dialog.getDialogPane();
    pane.getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

    GridPane grid = new GridPane();
    grid.setHgap(12);
    grid.setVgap(10);
    grid.setPadding(new Insets(16));

    Map<String, TextField> textByKey = new LinkedHashMap<>();
    Map<String, ComboBox<String>> comboByKey = new LinkedHashMap<>();

    int row = 0;
    for (MacroParameterSpec spec : macro.parameters()) {
      grid.add(new Label(spec.label()), 0, row);
      switch (spec.type()) {
        case STRING, INTEGER -> {
          TextField tf = new TextField();
          if (spec.defaultValue() != null) {
            tf.setText(spec.defaultValue());
          }
          textByKey.put(spec.key(), tf);
          grid.add(tf, 1, row);
        }
        case CHOICE -> {
          ComboBox<String> combo = new ComboBox<>();
          combo.setEditable(false);
          combo.getItems().addAll(spec.options());
          applyDefaultCombo(combo, spec.defaultValue());
          comboByKey.put(spec.key(), combo);
          grid.add(combo, 1, row);
        }
        default -> {
          ComboBox<String> combo = new ComboBox<>();
          combo.setEditable(true);
          combo.getItems().addAll(safe.idsFor(spec.type()));
          applyDefaultCombo(combo, spec.defaultValue());
          comboByKey.put(spec.key(), combo);
          grid.add(combo, 1, row);
        }
      }
      row++;
    }

    pane.setContent(grid);
    if (owner != null) {
      dialog.initOwner(owner);
    }

    Button okBtn = (Button) pane.lookupButton(ButtonType.OK);
    okBtn.addEventFilter(
        ActionEvent.ACTION,
        ev -> {
          Optional<String> err = validate(macro, textByKey, comboByKey, uiText);
          if (err.isPresent()) {
            ev.consume();
            Alert a = new Alert(Alert.AlertType.WARNING);
            a.setTitle(uiText.getString("authoring.macro.parameters.title"));
            a.setHeaderText(null);
            a.setContentText(err.get());
            a.showAndWait();
          }
        });

    dialog.setResultConverter(
        button -> {
          if (button != ButtonType.OK) {
            return null;
          }
          return collectValues(macro, textByKey, comboByKey);
        });

    return dialog.showAndWait();
  }

  private static Optional<String> validate(
      MacroIndexItem macro,
      Map<String, TextField> textByKey,
      Map<String, ComboBox<String>> comboByKey,
      ResourceBundle uiText) {
    for (MacroParameterSpec spec : macro.parameters()) {
      String v = readValue(spec, textByKey, comboByKey);
      if (v.isBlank()) {
        return Optional.of(
            String.format(uiText.getString("authoring.macro.parameters.fillIn"), spec.label()));
      }
      if (spec.type() == MacroParameterType.INTEGER) {
        try {
          Integer.parseInt(v);
        } catch (NumberFormatException e) {
          return Optional.of(
              String.format(
                  uiText.getString("authoring.macro.parameters.wholeNumber"), spec.label()));
        }
      }
      if (spec.type() == MacroParameterType.CHOICE && !spec.options().contains(v)) {
        return Optional.of(
            String.format(uiText.getString("authoring.macro.parameters.validOption"), spec.label()));
      }
    }
    return Optional.empty();
  }

  private static Map<String, String> collectValues(
      MacroIndexItem macro,
      Map<String, TextField> textByKey,
      Map<String, ComboBox<String>> comboByKey) {
    Map<String, String> out = new LinkedHashMap<>();
    for (MacroParameterSpec spec : macro.parameters()) {
      out.put(spec.key(), readValue(spec, textByKey, comboByKey));
    }
    return out;
  }

  private static String readValue(
      MacroParameterSpec spec,
      Map<String, TextField> textByKey,
      Map<String, ComboBox<String>> comboByKey) {
    TextField tf = textByKey.get(spec.key());
    if (tf != null) {
      return tf.getText().trim();
    }
    ComboBox<String> cb = comboByKey.get(spec.key());
    if (cb == null) {
      return "";
    }
    if (cb.getValue() != null && !cb.getValue().isBlank()) {
      return cb.getValue().trim();
    }
    String ed = cb.getEditor().getText();
    return ed != null ? ed.trim() : "";
  }

  private static void applyDefaultCombo(ComboBox<String> combo, String defaultValue) {
    if (defaultValue != null && !defaultValue.isBlank()) {
      if (combo.getItems().contains(defaultValue)) {
        combo.setValue(defaultValue);
        return;
      }
      combo.getEditor().setText(defaultValue);
      return;
    }
    if (!combo.getItems().isEmpty()) {
      combo.setValue(combo.getItems().get(0));
    }
  }
}
