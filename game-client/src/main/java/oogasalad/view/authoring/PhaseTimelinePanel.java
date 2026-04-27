package oogasalad.view.authoring;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import oogasalad.model.authoring.macro.MacroAuthoringContext;
import oogasalad.model.authoring.macro.MacroScopes;
import oogasalad.model.authoring.macro.MacroSelection;
import oogasalad.model.authoring.Phase;
import oogasalad.model.authoring.Procedure;
import oogasalad.model.authoring.Step;
import oogasalad.view.authoring.macro.AuthoringMacroMenu;
import oogasalad.view.authoring.macro.MacroAlerts;
import oogasalad.view.authoring.macro.ParameterizedStepMacroRunner;
import oogasalad.view.authoring.step.StepCardView;
import oogasalad.view.authoring.step.StepEditorContext;
import oogasalad.view.authoring.tutorial.AuthoringTutorial;

/**
 * Phases tab layout: a horizontal scrollable timeline of phase chips, reorder controls, and a
 * detail area that lists sentence cards for the selected phase. Procedure definitions are kept in
 * memory for save and load but are not edited here.
 *
 * @author Andrew Li
 * @author Lydia Jung
 */
public class PhaseTimelinePanel extends BorderPane {

  private static final int MAX_STEP_ID_SUFFIX_PROBE = 10_000;

  private final List<String> phaseOrder = new ArrayList<>();
  private final Map<String, Phase> phaseModels = new LinkedHashMap<>();
  private final Map<String, Procedure> procedures = new LinkedHashMap<>();

  private final HBox chipRow = new HBox(0);
  private final ScrollPane chipScroll = new ScrollPane(chipRow);
  private final Button moveLeftBtn = new Button("\u25C0 Move Left");
  private final Button moveRightBtn = new Button("Move Right \u25B6");
  private final Button deletePhaseBtn = new Button("Delete phase");
  private final VBox centerPane = new VBox(8);
  private final Label phaseHeading = new Label();

  private Supplier<StepEditorContext> baseContextSupplier = StepEditorContext::empty;
  private Supplier<MacroAuthoringContext> macroContextSupplier = MacroAuthoringContext::empty;
  private Runnable onPhaseOrderMutated = () -> {};
  private Runnable onStepsMutated = () -> {};

  private String selectedPhaseName;

  /**
   * Creates the panel with an empty timeline, disabled move buttons, and an empty center message.
   */
  public PhaseTimelinePanel() {
    getStyleClass().add("authoring-panel");
    chipScroll.setFitToHeight(true);
    chipScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
    chipScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
    chipScroll.setPannable(true);
    chipScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
    chipScroll.setPadding(Insets.EMPTY);
    chipRow.setAlignment(Pos.CENTER_LEFT);
    chipRow.setPadding(new Insets(4, 0, 4, 0));

    moveLeftBtn.setOnAction(e -> moveSelectedPhase(-1));
    moveRightBtn.setOnAction(e -> moveSelectedPhase(1));
    AuthoringTutorial.register(moveLeftBtn, "authoring.tutorial.phases.moveLeft");
    AuthoringTutorial.register(moveRightBtn, "authoring.tutorial.phases.moveRight");
    updateMoveButtons();

    Button addPhaseBtn = new Button("+ Add phase");
    addPhaseBtn.getStyleClass().addAll("action-btn", "authoring-toolbar-btn");
    addPhaseBtn.setOnAction(e -> promptAndAddPhase());
    AuthoringTutorial.register(addPhaseBtn, "authoring.tutorial.phases.addPhase");

    deletePhaseBtn.getStyleClass().addAll("action-btn", "authoring-toolbar-btn");
    deletePhaseBtn.setOnAction(e -> promptAndDeletePhase());
    AuthoringTutorial.register(deletePhaseBtn, "authoring.tutorial.phases.deletePhase");

    MenuButton phaseMacros =
        AuthoringMacroMenu.createGrouped(MacroScopes.PHASES, this::insertPhaseMacro);
    AuthoringTutorial.register(phaseMacros, "authoring.tutorial.phases.macroMenu");

    HBox reorderBar =
        new HBox(8, phaseMacros, addPhaseBtn, deletePhaseBtn, moveLeftBtn, moveRightBtn);
    reorderBar.setAlignment(Pos.CENTER_LEFT);
    reorderBar.setPadding(new Insets(4, 0, 0, 0));

    VBox topRegion = new VBox(6, chipScroll, reorderBar);
    VBox.setVgrow(chipScroll, Priority.NEVER);
    setTop(topRegion);
    BorderPane.setMargin(topRegion, new Insets(10, 10, 8, 10));

    phaseHeading.getStyleClass().add("phase-detail-heading");
    AuthoringTutorial.register(phaseHeading, "authoring.tutorial.phases.phaseHeading");
    centerPane.setPadding(new Insets(0, 10, 10, 10));
    BorderPane.setMargin(centerPane, new Insets(0, 0, 0, 0));
    setCenter(centerPane);
    showEmptyCenter("No phases loaded. Load a game or add phases to the definition.");
  }

  /**
   * Supplies zone, deck, pool, and player ids from the rest of the authoring UI. The timeline
   * merges current phase order and procedure names into the context for the step editor dialog.
   *
   * @param baseSupplier callback that returns a base context from other tabs
   */
  public void setBaseContextSupplier(Supplier<StepEditorContext> baseSupplier) {
    this.baseContextSupplier = baseSupplier != null ? baseSupplier : StepEditorContext::empty;
  }

  /**
   * Called after the user reorders phases with Move Left or Move Right.
   *
   * @param callback action to run after each successful reorder, or null to clear
   */
  public void setOnPhaseOrderMutated(Runnable callback) {
    this.onPhaseOrderMutated = callback != null ? callback : () -> {};
  }

  /**
   * Called after the user confirms an edit or delete on a step, or adds a step from the card view.
   *
   * @param callback action to mark the document unsaved, or null to clear
   */
  public void setOnStepsMutated(Runnable callback) {
    this.onStepsMutated = callback != null ? callback : () -> {};
  }

  /**
   * Supplies deck/zone/player/etc. ids from the rest of the authoring UI for parameterized phase
   * macros.
   */
  public void setMacroContextSupplier(Supplier<MacroAuthoringContext> supplier) {
    this.macroContextSupplier = supplier != null ? supplier : MacroAuthoringContext::empty;
  }

  /**
   * Replaces all phase and procedure state from the given definition fragments, rebuilds the
   * timeline, and selects the first phase when the order is non-empty.
   *
   * @param order ordered phase names, may be empty
   * @param phases map of phase name to phase steps
   * @param procs procedure map preserved for saving; not shown in this panel
   */
  public void load(
      List<String> order, Map<String, Phase> phases, Map<String, Procedure> procs) {
    phaseOrder.clear();
    phaseModels.clear();
    procedures.clear();
    selectedPhaseName = null;

    if (order != null) {
      phaseOrder.addAll(order);
    }
    if (phases != null) {
      for (Map.Entry<String, Phase> entry : phases.entrySet()) {
        phaseModels.put(entry.getKey(), new Phase(entry.getValue().steps()));
        if (!phaseOrder.contains(entry.getKey())) {
          phaseOrder.add(entry.getKey());
        }
      }
    }
    if (procs != null) {
      procedures.putAll(procs);
    }

    rebuildChipRow();
    if (phaseOrder.isEmpty()) {
      showEmptyCenter("No phases loaded. Load a game or add phases to the definition.");
    } else {
      selectPhase(phaseOrder.get(0));
    }
    updateMoveButtons();
  }

  /**
   * Returns the current ordered phase names, matching the timeline left-to-right order.
   *
   * @return a new list copy
   */
  public List<String> buildPhaseOrder() {
    return new ArrayList<>(phaseOrder);
  }

  /**
   * Builds a map of phase name to phase object from the edited models.
   *
   * @return phases keyed in phase order
   */
  public Map<String, Phase> buildPhases() {
    Map<String, Phase> result = new LinkedHashMap<>();
    for (String name : phaseOrder) {
      Phase p = phaseModels.get(name);
      if (p != null) {
        result.put(name, p);
      } else {
        result.put(name, new Phase(List.of()));
      }
    }
    return result;
  }

  /**
   * Returns procedures loaded from the file, unchanged unless a future editor mutates them.
   *
   * @return a copy of the procedure map
   */
  public Map<String, Procedure> buildProcedures() {
    return new LinkedHashMap<>(procedures);
  }

  private void showEmptyCenter(String message) {
    centerPane.getChildren().clear();
    Label msg = new Label(message);
    msg.setWrapText(true);
    AuthoringTutorial.register(msg, "authoring.tutorial.phases.emptyMessage");
    centerPane.getChildren().add(msg);
  }

  private void selectPhase(String phaseName) {
    if (phaseName == null || !phaseOrder.contains(phaseName)) {
      return;
    }
    selectedPhaseName = phaseName;
    rebuildChipRow();
    showPhaseStepCards(phaseName);
    updateMoveButtons();
  }

  private void showPhaseStepCards(String phaseName) {
    centerPane.getChildren().clear();
    phaseHeading.setText("Phase: " + phaseName);
    Phase phase = phaseModels.computeIfAbsent(phaseName, k -> new Phase(List.of()));
    StepCardView cards = new StepCardView(phase, () -> onStepsMutated.run());
    cards.setContextSupplier(
        () -> {
          StepEditorContext base = baseContextSupplier.get();
          return new StepEditorContext(
              base.zoneIds(),
              base.perPlayerZoneIds(),
              base.deckIds(),
              base.poolIds(),
              base.playerIds(),
              new ArrayList<>(phaseOrder),
              new ArrayList<>(procedures.keySet()),
              base.paramNames());
        });
    ScrollPane cardScroll = new ScrollPane(cards);
    cardScroll.setFitToWidth(true);
    cardScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
    centerPane.getChildren().addAll(phaseHeading, cardScroll);
    VBox.setVgrow(cardScroll, Priority.ALWAYS);
  }

  private void rebuildChipRow() {
    chipRow.getChildren().clear();
    for (int i = 0; i < phaseOrder.size(); i++) {
      String name = phaseOrder.get(i);
      StackPane chip = new StackPane();
      chip.setMinHeight(40);
      chip.setPrefHeight(40);
      chip.setMinWidth(90);
      Label label = new Label(name);
      label.setMaxWidth(Double.MAX_VALUE);
      label.setAlignment(Pos.CENTER);
      label.getStyleClass().add("phase-chip-label");
      StackPane.setAlignment(label, Pos.CENTER);
      chip.getChildren().add(label);
      boolean selected = name.equals(selectedPhaseName);
      chip.getStyleClass().setAll(selected ? "phase-chip-selected" : "phase-chip");
      AuthoringTutorial.register(chip, "authoring.tutorial.phases.phaseChip");
      chip.setOnMouseClicked(e -> selectPhase(name));
      chipRow.getChildren().add(chip);

      if (i < phaseOrder.size() - 1) {
        Label arrow = new Label("\u2192");
        arrow.getStyleClass().add("phase-timeline-arrow");
        arrow.setPadding(new Insets(0, 4, 0, 4));
        arrow.setAlignment(Pos.CENTER);
        AuthoringTutorial.register(arrow, "authoring.tutorial.phases.timelineArrow");
        chipRow.getChildren().add(arrow);
      }
    }
  }

  private void promptAndAddPhase() {
    TextInputDialog dialog = new TextInputDialog(suggestNextPhaseName());
    dialog.setTitle("Add phase");
    dialog.setHeaderText("Enter a unique name for the new phase.");
    dialog.setContentText("Phase name:");
    Optional<String> result = dialog.showAndWait();
    if (result.isEmpty()) {
      return;
    }
    String name = result.get().trim();
    if (name.isEmpty()) {
      return;
    }
    if (phaseOrder.contains(name)) {
      MacroAlerts.showWarning("Duplicate phase",
          "A phase named \"" + name + "\" already exists.");
      return;
    }
    phaseOrder.add(name);
    phaseModels.put(name, new Phase(List.of()));
    rebuildChipRow();
    selectPhase(name);
    onPhaseOrderMutated.run();
    updateMoveButtons();
  }

  private void promptAndDeletePhase() {
    if (selectedPhaseName == null || phaseOrder.isEmpty()) {
      return;
    }
    String toRemove = selectedPhaseName;
    Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
    confirm.setTitle("Delete phase");
    confirm.setHeaderText(null);
    confirm.setContentText(
        "Remove phase \""
            + toRemove
            + "\" and all of its steps? This cannot be undone.");
    Optional<ButtonType> choice = confirm.showAndWait();
    if (choice.isEmpty() || choice.get() != ButtonType.OK) {
      return;
    }
    int idx = phaseOrder.indexOf(toRemove);
    if (idx < 0) {
      return;
    }
    phaseOrder.remove(idx);
    phaseModels.remove(toRemove);
    rebuildChipRow();
    if (phaseOrder.isEmpty()) {
      selectedPhaseName = null;
      showEmptyCenter("No phases loaded. Load a game or add phases to the definition.");
    } else {
      int selectIdx = Math.min(idx, phaseOrder.size() - 1);
      selectPhase(phaseOrder.get(selectIdx));
    }
    onPhaseOrderMutated.run();
    updateMoveButtons();
  }

  private void insertPhaseMacro(MacroSelection selection) {
    if (selectedPhaseName == null || !phaseModels.containsKey(selectedPhaseName)) {
      Alert needPhase = new Alert(Alert.AlertType.INFORMATION);
      needPhase.setTitle("Macros");
      needPhase.setHeaderText(null);
      needPhase.setContentText("Select a phase in the timeline first, then choose a macro.");
      needPhase.showAndWait();
      return;
    }
    Phase phase = phaseModels.get(selectedPhaseName);
    Optional<List<Step>> stepsOpt =
        ParameterizedStepMacroRunner.load(
            selection,
            macroContextSupplier.get(),
            getScene() != null ? getScene().getWindow() : null);
    if (stepsOpt.isEmpty()) {
      return;
    }
    List<Step> steps = stepsOpt.get();
    if (!phase.getSteps().isEmpty()) {
      Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
      confirm.setTitle("Insert macro");
      confirm.setHeaderText(null);
      confirm.setContentText(
          "This phase already has steps. Append the macro steps to the end?");
      Optional<ButtonType> choice = confirm.showAndWait();
      if (choice.isEmpty() || choice.get() != ButtonType.OK) {
        return;
      }
    }
    phase.getSteps().addAll(steps);
    onStepsMutated.run();
    showPhaseStepCards(selectedPhaseName);
  }

  private String suggestNextPhaseName() {
    for (int n = 1; n < MAX_STEP_ID_SUFFIX_PROBE; n++) {
      String candidate = "phase_" + n;
      if (!phaseOrder.contains(candidate) && !phaseModels.containsKey(candidate)) {
        return candidate;
      }
    }
    return "phase";
  }

  private void moveSelectedPhase(int delta) {
    if (selectedPhaseName == null) {
      return;
    }
    int idx = phaseOrder.indexOf(selectedPhaseName);
    if (idx < 0) {
      return;
    }
    int next = idx + delta;
    if (next < 0 || next >= phaseOrder.size()) {
      return;
    }
    Collections.swap(phaseOrder, idx, next);
    rebuildChipRow();
    showPhaseStepCards(selectedPhaseName);
    onPhaseOrderMutated.run();
    updateMoveButtons();
  }

  private void updateMoveButtons() {
    boolean none = selectedPhaseName == null || phaseOrder.isEmpty();
    int idx = none ? -1 : phaseOrder.indexOf(selectedPhaseName);
    deletePhaseBtn.setDisable(none);
    moveLeftBtn.setDisable(none || idx <= 0);
    moveRightBtn.setDisable(none || idx < 0 || idx >= phaseOrder.size() - 1);
  }
}
