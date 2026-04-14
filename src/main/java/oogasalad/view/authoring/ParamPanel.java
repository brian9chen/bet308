package oogasalad.view.authoring;

import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import oogasalad.model.authoring.GameParameter;
import oogasalad.model.authoring.MacroScopes;
import oogasalad.model.authoring.MacroSelection;

/**
 * Authoring panel for game parameters (typed constants with defaults).
 */
public class ParamPanel extends VBox {

  private final ListView<String> paramList = new ListView<>();
  private final Map<String, GameParameter> params = new LinkedHashMap<>();
  private final TextField newParamName = new TextField();
  private final ComboBox<String> typeBox = new ComboBox<>();
  private final TextField defaultField = new TextField();
  private boolean suppressWriteBack;

  private Runnable onMacroApplied = () -> {};

  public ParamPanel() {
    getStyleClass().add("authoring-panel");
    setPadding(new Insets(20));
    setSpacing(12);

    Label heading = new Label("Game Parameters");
    heading.getStyleClass().add("authoring-heading");

    Label hint = new Label(
        "Parameters are constants accessible in expressions as $params.<name>.");
    hint.getStyleClass().add("authoring-hint");
    hint.setWrapText(true);

    typeBox.getItems().addAll("number", "string", "boolean");
    typeBox.setValue("number");

    newParamName.setPromptText("Parameter name");
    newParamName.setPrefWidth(160);
    defaultField.setPromptText("Default value");
    defaultField.setPrefWidth(120);

    Button addBtn = new Button("Add Parameter");
    addBtn.getStyleClass().addAll("action-btn", "btn-active");
    addBtn.setOnAction(e -> {
      String name = newParamName.getText().trim();
      if (!name.isEmpty() && !params.containsKey(name)) {
        Object val = parseDefault(typeBox.getValue(), defaultField.getText().trim());
        params.put(name, new GameParameter(typeBox.getValue(), val));
        paramList.getItems().add(name);
        newParamName.clear();
        defaultField.clear();
      }
    });

    Button removeBtn = new Button("Remove");
    removeBtn.getStyleClass().add("action-btn");
    removeBtn.setOnAction(e -> {
      String sel = paramList.getSelectionModel().getSelectedItem();
      if (sel != null) {
        params.remove(sel);
        paramList.getItems().remove(sel);
      }
    });

    paramList.getSelectionModel().selectedItemProperty().addListener((obs, old, sel) -> {
      if (sel != null && params.containsKey(sel)) {
        suppressWriteBack = true;
        GameParameter gp = params.get(sel);
        typeBox.setValue(gp.type());
        defaultField.setText(gp.defaultValue() != null ? String.valueOf(gp.defaultValue()) : "");
        suppressWriteBack = false;
      }
    });

    Runnable writeBackSelected = () -> {
      if (suppressWriteBack) {
        return;
      }
      String sel = paramList.getSelectionModel().getSelectedItem();
      if (sel != null) {
        Object val = parseDefault(typeBox.getValue(), defaultField.getText().trim());
        params.put(sel, new GameParameter(typeBox.getValue(), val));
      }
    };
    typeBox.valueProperty().addListener((obs, o, n) -> writeBackSelected.run());
    defaultField.textProperty().addListener((obs, o, n) -> writeBackSelected.run());

    GridPane props = new GridPane();
    props.setHgap(10);
    props.setVgap(8);
    props.addRow(0, label("Type"), typeBox);
    props.addRow(1, label("Default"), defaultField);

    HBox controls = new HBox(8, newParamName, addBtn, removeBtn);
    controls.setAlignment(Pos.CENTER_LEFT);

    paramList.setPrefHeight(180);

    HBox split = new HBox(16, paramList, props);
    HBox.setHgrow(paramList, Priority.ALWAYS);
    VBox.setVgrow(split, Priority.ALWAYS);

    getChildren().addAll(heading, hint, controls, split);
  }

  /** Tab-scoped macros from {@code macros/params/}. */
  public void installMacros(Runnable markDirty) {
    this.onMacroApplied = markDirty != null ? markDirty : () -> {};
    HBox bar =
        new HBox(8, AuthoringMacroMenu.create(MacroScopes.PARAMS, this::applyParameterMacro));
    bar.setAlignment(Pos.CENTER_LEFT);
    getChildren().add(0, bar);
  }

  private void applyParameterMacro(MacroSelection selection) {
    if (hasParameterAuthoringContent()) {
      Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
      confirm.setTitle("Apply parameter macro");
      confirm.setHeaderText(null);
      confirm.setContentText("Replace all game parameters with this macro?");
      Optional<ButtonType> choice = confirm.showAndWait();
      if (choice.isEmpty() || choice.get() != ButtonType.OK) {
        return;
      }
    }
    try (InputStream in = getClass().getResourceAsStream(selection.fullClasspath())) {
      if (in == null) {
        throw new IOException("Resource not found: " + selection.fullClasspath());
      }
      ParamMacroApplier.apply(in, this);
      onMacroApplied.run();
    } catch (IOException ex) {
      Alert alert = new Alert(Alert.AlertType.ERROR);
      alert.setTitle("Macro failed");
      alert.setHeaderText(null);
      alert.setContentText(ex.getMessage());
      alert.showAndWait();
    }
  }

  private boolean hasParameterAuthoringContent() {
    return !params.isEmpty();
  }

  public void load(Map<String, GameParameter> defs) {
    params.clear();
    paramList.getItems().clear();
    if (defs != null) {
      params.putAll(defs);
      paramList.getItems().addAll(defs.keySet());
    }
  }

  public Map<String, GameParameter> build() {
    return new LinkedHashMap<>(params);
  }

  private Object parseDefault(String type, String text) {
    if (text.isEmpty()) {
      return null;
    }
    return switch (type) {
      case "number" -> {
        try {
          yield Integer.parseInt(text);
        } catch (NumberFormatException e) {
          try {
            yield Double.parseDouble(text);
          } catch (NumberFormatException e2) {
            yield 0;
          }
        }
      }
      case "boolean" -> Boolean.parseBoolean(text);
      default -> text;
    };
  }

  private Label label(String text) {
    Label l = new Label(text);
    l.getStyleClass().add("authoring-label");
    return l;
  }
}
