package oogasalad.view.authoring;

import java.util.LinkedHashMap;
import java.util.Map;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import oogasalad.model.authoring.MacroScopes;
import oogasalad.model.authoring.ZoneDefinition;

/**
 * Authoring panel for zone definitions (draw piles, hands, discard piles, etc.).
 */
public class ZonePanel extends VBox {

  private final ListView<String> zoneList = new ListView<>();
  private final Map<String, ZoneDefinition> zones = new LinkedHashMap<>();
  private final TextField newZoneId = new TextField();
  private final TextField ownerField = new TextField();
  private final ComboBox<String> visibilityBox = new ComboBox<>();
  private final ComboBox<String> orderingBox = new ComboBox<>();
  private final CheckBox perPlayerCheck = new CheckBox("Per-Player Zone");
  private boolean suppressWriteBack;

  public ZonePanel() {
    getStyleClass().add("authoring-panel");
    setPadding(new Insets(20));
    setSpacing(12);

    Label heading = new Label("Zone Definitions");
    heading.getStyleClass().add("authoring-heading");

    visibilityBox.getItems().addAll("faceDown", "faceUp", "ownerOnly");
    visibilityBox.setValue("faceDown");
    orderingBox.getItems().addAll("stack", "list");
    orderingBox.setValue("stack");
    ownerField.setPromptText("Owner player ID (or leave empty for shared)");

    newZoneId.setPromptText("Zone ID (e.g. drawPile, hand)");
    newZoneId.setPrefWidth(180);

    Button addBtn = new Button("Add Zone");
    addBtn.getStyleClass().addAll("action-btn", "btn-active");
    addBtn.setOnAction(e -> {
      String id = newZoneId.getText().trim();
      if (!id.isEmpty() && !zones.containsKey(id)) {
        ZoneDefinition zd = new ZoneDefinition(
            id,
            ownerField.getText().isBlank() ? null : ownerField.getText().trim(),
            Map.of("default", visibilityBox.getValue()),
            orderingBox.getValue(),
            perPlayerCheck.isSelected());
        zones.put(id, zd);
        zoneList.getItems().add(id);
        newZoneId.clear();
      }
    });

    Button removeBtn = new Button("Remove");
    removeBtn.getStyleClass().add("action-btn");
    removeBtn.setOnAction(e -> {
      String sel = zoneList.getSelectionModel().getSelectedItem();
      if (sel != null) {
        zones.remove(sel);
        zoneList.getItems().remove(sel);
      }
    });

    zoneList.getSelectionModel().selectedItemProperty().addListener((obs, old, sel) -> {
      if (sel != null && zones.containsKey(sel)) {
        suppressWriteBack = true;
        ZoneDefinition zd = zones.get(sel);
        ownerField.setText(zd.owner() != null ? zd.owner() : "");
        visibilityBox.setValue(
            zd.visibility() != null ? zd.visibility().getOrDefault("default", "faceDown")
                : "faceDown");
        orderingBox.setValue(zd.ordering() != null ? zd.ordering() : "stack");
        perPlayerCheck.setSelected(zd.perPlayer());
        suppressWriteBack = false;
      }
    });

    Runnable writeBackSelected = () -> {
      if (suppressWriteBack) {
        return;
      }
      String sel = zoneList.getSelectionModel().getSelectedItem();
      if (sel != null) {
        zones.put(sel, new ZoneDefinition(
            sel,
            ownerField.getText().isBlank() ? null : ownerField.getText().trim(),
            Map.of("default", visibilityBox.getValue()),
            orderingBox.getValue(),
            perPlayerCheck.isSelected()));
      }
    };
    ownerField.textProperty().addListener((obs, o, n) -> writeBackSelected.run());
    visibilityBox.valueProperty().addListener((obs, o, n) -> writeBackSelected.run());
    orderingBox.valueProperty().addListener((obs, o, n) -> writeBackSelected.run());
    perPlayerCheck.selectedProperty().addListener((obs, o, n) -> writeBackSelected.run());

    GridPane props = new GridPane();
    props.setHgap(10);
    props.setVgap(8);
    int row = 0;
    props.addRow(row++, label("Owner"), ownerField);
    props.addRow(row++, label("Visibility"), visibilityBox);
    props.addRow(row++, label("Ordering"), orderingBox);
    props.addRow(row++, label(""), perPlayerCheck);

    HBox controls = new HBox(8, newZoneId, addBtn, removeBtn);
    controls.setAlignment(Pos.CENTER_LEFT);

    zoneList.setPrefHeight(150);

    HBox split = new HBox(16, zoneList, props);
    HBox.setHgrow(zoneList, Priority.ALWAYS);
    VBox.setVgrow(split, Priority.ALWAYS);

    getChildren().addAll(heading, controls, split);
  }

  /** Tab-scoped macros from {@code macros/zones/}. */
  public void installMacros(Runnable markDirty) {
    HBox bar = new HBox(8, AuthoringMacroMenu.create(MacroScopes.ZONES, p -> {}));
    bar.setAlignment(Pos.CENTER_LEFT);
    getChildren().add(0, bar);
  }

  public void load(Map<String, ZoneDefinition> defs) {
    zones.clear();
    zoneList.getItems().clear();
    if (defs != null) {
      zones.putAll(defs);
      zoneList.getItems().addAll(defs.keySet());
    }
  }

  public Map<String, ZoneDefinition> build() {
    return new LinkedHashMap<>(zones);
  }

  private Label label(String text) {
    Label l = new Label(text);
    l.getStyleClass().add("authoring-label");
    return l;
  }
}
