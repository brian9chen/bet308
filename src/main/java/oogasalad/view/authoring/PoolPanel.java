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
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import oogasalad.model.authoring.MacroScopes;
import oogasalad.model.authoring.MacroSelection;
import oogasalad.model.authoring.PoolDefinition;

/**
 * Authoring panel for money pool definitions (e.g. pot in poker).
 */
public class PoolPanel extends VBox {

  private final ListView<String> poolList = new ListView<>();
  private final Map<String, PoolDefinition> pools = new LinkedHashMap<>();
  private final TextField newPoolId = new TextField();
  private final Spinner<Integer> initialValueSpinner =
      new Spinner<>(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 100_000, 0, 10));
  private boolean suppressWriteBack;

  private Runnable onMacroApplied = () -> {};

  public PoolPanel() {
    getStyleClass().add("authoring-panel");
    setPadding(new Insets(20));
    setSpacing(12);

    Label heading = new Label("Pool Definitions");
    heading.getStyleClass().add("authoring-heading");

    Label hint = new Label(
        "Pools are named containers for accumulating money. "
            + "Use depositToPool, awardPool, resetPool actions to manipulate them.");
    hint.getStyleClass().add("authoring-hint");
    hint.setWrapText(true);

    newPoolId.setPromptText("Pool ID (e.g. pot)");
    newPoolId.setPrefWidth(160);

    Button addBtn = new Button("Add Pool");
    addBtn.getStyleClass().addAll("action-btn", "btn-active");
    addBtn.setOnAction(e -> {
      String id = newPoolId.getText().trim();
      if (!id.isEmpty() && !pools.containsKey(id)) {
        pools.put(id, new PoolDefinition(id, initialValueSpinner.getValue()));
        poolList.getItems().add(id);
        newPoolId.clear();
      }
    });

    Button removeBtn = new Button("Remove");
    removeBtn.getStyleClass().add("action-btn");
    removeBtn.setOnAction(e -> {
      String sel = poolList.getSelectionModel().getSelectedItem();
      if (sel != null) {
        pools.remove(sel);
        poolList.getItems().remove(sel);
      }
    });

    initialValueSpinner.setEditable(true);

    poolList.getSelectionModel().selectedItemProperty().addListener((obs, old, sel) -> {
      if (sel != null && pools.containsKey(sel)) {
        suppressWriteBack = true;
        initialValueSpinner.getValueFactory().setValue(pools.get(sel).initialValue());
        suppressWriteBack = false;
      }
    });

    initialValueSpinner.valueProperty().addListener((obs, o, n) -> {
      if (suppressWriteBack) {
        return;
      }
      String sel = poolList.getSelectionModel().getSelectedItem();
      if (sel != null) {
        pools.put(sel, new PoolDefinition(sel, n));
      }
    });

    GridPane props = new GridPane();
    props.setHgap(10);
    props.setVgap(8);
    props.addRow(0, label("Initial Value"), initialValueSpinner);

    HBox controls = new HBox(8, newPoolId, addBtn, removeBtn);
    controls.setAlignment(Pos.CENTER_LEFT);

    poolList.setPrefHeight(140);

    HBox split = new HBox(16, poolList, props);
    HBox.setHgrow(poolList, Priority.ALWAYS);
    VBox.setVgrow(split, Priority.ALWAYS);

    getChildren().addAll(heading, hint, controls, split);
  }

  /** Tab-scoped macros from {@code macros/pools/}. */
  public void installMacros(Runnable markDirty) {
    this.onMacroApplied = markDirty != null ? markDirty : () -> {};
    HBox bar =
        new HBox(8, AuthoringMacroMenu.create(MacroScopes.POOLS, this::applyPoolMacro));
    bar.setAlignment(Pos.CENTER_LEFT);
    getChildren().add(0, bar);
  }

  private void applyPoolMacro(MacroSelection selection) {
    if (hasPoolAuthoringContent()) {
      Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
      confirm.setTitle("Apply pool macro");
      confirm.setHeaderText(null);
      confirm.setContentText("Replace all pool definitions with this macro?");
      Optional<ButtonType> choice = confirm.showAndWait();
      if (choice.isEmpty() || choice.get() != ButtonType.OK) {
        return;
      }
    }
    try (InputStream in = getClass().getResourceAsStream(selection.fullClasspath())) {
      if (in == null) {
        throw new IOException("Resource not found: " + selection.fullClasspath());
      }
      PoolMacroApplier.apply(in, this);
      onMacroApplied.run();
    } catch (IOException ex) {
      Alert alert = new Alert(Alert.AlertType.ERROR);
      alert.setTitle("Macro failed");
      alert.setHeaderText(null);
      alert.setContentText(ex.getMessage());
      alert.showAndWait();
    }
  }

  private boolean hasPoolAuthoringContent() {
    return !pools.isEmpty();
  }

  public void load(Map<String, PoolDefinition> defs) {
    pools.clear();
    poolList.getItems().clear();
    if (defs != null) {
      pools.putAll(defs);
      poolList.getItems().addAll(defs.keySet());
    }
  }

  public Map<String, PoolDefinition> build() {
    return new LinkedHashMap<>(pools);
  }

  private Label label(String text) {
    Label l = new Label(text);
    l.getStyleClass().add("authoring-label");
    return l;
  }
}
