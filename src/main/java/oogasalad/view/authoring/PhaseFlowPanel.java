package oogasalad.view.authoring;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import oogasalad.model.authoring.Phase;
import oogasalad.model.authoring.Procedure;
import oogasalad.model.authoring.Step;

/**
 * Authoring panel for phase ordering, phase step editing, and procedure management.
 * Integrates a {@link StepEditorPanel} for visual step editing.
 */
public class PhaseFlowPanel extends VBox {

  private final ListView<String> phaseList = new ListView<>();
  private final ListView<String> procedureList = new ListView<>();
  private final Map<String, List<Step>> phaseSteps = new LinkedHashMap<>();
  private final Map<String, Procedure> procedures = new LinkedHashMap<>();
  private final List<String> phaseOrder = new ArrayList<>();
  private final StepEditorPanel stepEditor = new StepEditorPanel();
  private final TextField newPhaseName = new TextField();
  private final TextField newProcName = new TextField();

  /**
   * Sets a base context supplier that provides zones, decks, pools, and player IDs from the other
   * authoring panels. This panel enriches it with its own phase and procedure names.
   */
  public void setBaseContextSupplier(Supplier<StepEditorContext> baseSupplier) {
    stepEditor.setContextSupplier(() -> {
      StepEditorContext base = baseSupplier.get();
      return new StepEditorContext(
          base.zoneIds(),
          base.perPlayerZoneIds(),
          base.deckIds(),
          base.poolIds(),
          base.playerIds(),
          new ArrayList<>(phaseOrder),
          new ArrayList<>(procedures.keySet()));
    });
  }

  public PhaseFlowPanel() {
    getStyleClass().add("authoring-panel");
    setPadding(new Insets(10));
    setSpacing(8);

    VBox phaseSection = buildPhaseSection();
    VBox procedureSection = buildProcedureSection();

    VBox leftColumn = new VBox(8, phaseSection, procedureSection);
    leftColumn.setPrefWidth(240);
    leftColumn.setMinWidth(200);

    VBox editorSection = new VBox(8);
    Label editorHeading = new Label("Step Editor");
    editorHeading.getStyleClass().add("authoring-heading");
    VBox.setVgrow(stepEditor, Priority.ALWAYS);
    editorSection.getChildren().addAll(editorHeading, stepEditor);

    SplitPane split = new SplitPane(leftColumn, editorSection);
    split.setDividerPositions(0.25);
    VBox.setVgrow(split, Priority.ALWAYS);

    getChildren().add(split);
  }

  private VBox buildPhaseSection() {
    Label heading = new Label("Phases (in order)");
    heading.getStyleClass().add("authoring-heading");

    newPhaseName.setPromptText("Phase name");
    newPhaseName.setPrefWidth(120);

    Button addBtn = new Button("+");
    addBtn.getStyleClass().addAll("action-btn", "btn-active");
    addBtn.setOnAction(e -> {
      String name = newPhaseName.getText().trim();
      if (!name.isEmpty() && !phaseSteps.containsKey(name)) {
        phaseOrder.add(name);
        phaseSteps.put(name, new ArrayList<>());
        phaseList.getItems().add(name);
        newPhaseName.clear();
      }
    });

    Button removeBtn = new Button("-");
    removeBtn.getStyleClass().add("action-btn");
    removeBtn.setOnAction(e -> {
      String sel = phaseList.getSelectionModel().getSelectedItem();
      if (sel != null) {
        phaseOrder.remove(sel);
        phaseSteps.remove(sel);
        phaseList.getItems().remove(sel);
      }
    });

    Button upBtn = new Button("Up");
    upBtn.getStyleClass().add("action-btn");
    upBtn.setOnAction(e -> movePhase(-1));

    Button downBtn = new Button("Down");
    downBtn.getStyleClass().add("action-btn");
    downBtn.setOnAction(e -> movePhase(1));

    phaseList.getSelectionModel().selectedItemProperty().addListener((obs, old, sel) -> {
      if (sel != null) {
        List<Step> steps = phaseSteps.getOrDefault(sel, new ArrayList<>());
        stepEditor.loadSteps(steps, updatedSteps -> phaseSteps.put(sel, updatedSteps));
      }
    });

    HBox controls = new HBox(4, newPhaseName, addBtn, removeBtn, upBtn, downBtn);
    controls.setAlignment(Pos.CENTER_LEFT);

    phaseList.setPrefHeight(160);
    VBox.setVgrow(phaseList, Priority.ALWAYS);

    VBox section = new VBox(6, heading, controls, phaseList);
    return section;
  }

  private VBox buildProcedureSection() {
    Label heading = new Label("Procedures");
    heading.getStyleClass().add("authoring-heading");

    newProcName.setPromptText("Procedure name");
    newProcName.setPrefWidth(120);

    Button addBtn = new Button("+");
    addBtn.getStyleClass().addAll("action-btn", "btn-active");
    addBtn.setOnAction(e -> {
      String name = newProcName.getText().trim();
      if (!name.isEmpty() && !procedures.containsKey(name)) {
        procedures.put(name, new Procedure(List.of(), new ArrayList<>()));
        procedureList.getItems().add(name);
        newProcName.clear();
      }
    });

    Button removeBtn = new Button("-");
    removeBtn.getStyleClass().add("action-btn");
    removeBtn.setOnAction(e -> {
      String sel = procedureList.getSelectionModel().getSelectedItem();
      if (sel != null) {
        procedures.remove(sel);
        procedureList.getItems().remove(sel);
      }
    });

    procedureList.getSelectionModel().selectedItemProperty().addListener((obs, old, sel) -> {
      if (sel != null) {
        Procedure proc = procedures.get(sel);
        List<Step> steps = proc != null ? new ArrayList<>(proc.steps()) : new ArrayList<>();
        stepEditor.loadSteps(steps,
            updatedSteps -> procedures.put(sel,
                new Procedure(proc != null ? proc.params() : List.of(), updatedSteps)));
      }
    });

    HBox controls = new HBox(4, newProcName, addBtn, removeBtn);
    controls.setAlignment(Pos.CENTER_LEFT);

    procedureList.setPrefHeight(120);

    VBox section = new VBox(6, heading, controls, procedureList);
    return section;
  }

  private void movePhase(int direction) {
    int idx = phaseList.getSelectionModel().getSelectedIndex();
    if (idx < 0) {
      return;
    }
    int newIdx = idx + direction;
    if (newIdx < 0 || newIdx >= phaseOrder.size()) {
      return;
    }
    String item = phaseOrder.remove(idx);
    phaseOrder.add(newIdx, item);
    phaseList.getItems().clear();
    phaseList.getItems().addAll(phaseOrder);
    phaseList.getSelectionModel().select(newIdx);
  }

  public void load(
      List<String> order, Map<String, Phase> phases, Map<String, Procedure> procs) {
    phaseOrder.clear();
    phaseSteps.clear();
    phaseList.getItems().clear();
    procedures.clear();
    procedureList.getItems().clear();

    if (order != null) {
      phaseOrder.addAll(order);
      phaseList.getItems().addAll(order);
    }
    if (phases != null) {
      for (Map.Entry<String, Phase> entry : phases.entrySet()) {
        phaseSteps.put(entry.getKey(), new ArrayList<>(entry.getValue().steps()));
        if (!phaseOrder.contains(entry.getKey())) {
          phaseOrder.add(entry.getKey());
          phaseList.getItems().add(entry.getKey());
        }
      }
    }
    if (procs != null) {
      procedures.putAll(procs);
      procedureList.getItems().addAll(procs.keySet());
    }
  }

  public List<String> buildPhaseOrder() {
    return new ArrayList<>(phaseOrder);
  }

  public Map<String, Phase> buildPhases() {
    Map<String, Phase> result = new LinkedHashMap<>();
    for (Map.Entry<String, List<Step>> entry : phaseSteps.entrySet()) {
      result.put(entry.getKey(), new Phase(entry.getValue()));
    }
    return result;
  }

  public Map<String, Procedure> buildProcedures() {
    return new LinkedHashMap<>(procedures);
  }
}
