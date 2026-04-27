package oogasalad.view.authoring.step;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import oogasalad.model.authoring.Phase;
import oogasalad.model.authoring.Step;
import oogasalad.model.sentence.StepSentenceFormatter;

/**
 * Shows each top-level step in a phase as sentence cards, including nested bodies for control-flow
 * steps. Top-level steps can be reordered with move buttons. Nested order is changed only through
 * Edit.
 *
 * @author Andrew Li
 */
public class StepCardView extends VBox {

  private final Phase phase;
  private final Runnable onChanged;
  private final StepSentenceFormatter sentenceFormatter = new StepSentenceFormatter();

  private Supplier<StepEditorContext> contextSupplier = StepEditorContext::empty;

  /**
   * Builds a card list for the given phase. The callback runs after a successful edit or delete, or
   * after adding a step.
   *
   * @param phase the phase whose top-level steps are shown; must not be null
   * @param onChanged invoked whenever the step list changes in a way that should be saved
   */
  public StepCardView(Phase phase, Runnable onChanged) {
    this.phase = Objects.requireNonNull(phase, "phase");
    this.onChanged = Objects.requireNonNull(onChanged, "onChanged");
    setSpacing(8);
    setPadding(new Insets(4, 0, 0, 0));
    refresh();
  }

  /**
   * Supplies zone, deck, pool, player, phase, and procedure ids for the embedded step editor in
   * the edit dialog.
   *
   * @param supplier context snapshot used when opening the dialog; must not be null
   */
  public void setContextSupplier(Supplier<StepEditorContext> supplier) {
    this.contextSupplier = supplier != null ? supplier : StepEditorContext::empty;
  }

  /**
   * Rebuilds all cards from the current phase steps.
   */
  public void refresh() {
    getChildren().clear();

    Button addBtn = new Button("+ Add Step");
    addBtn.getStyleClass().addAll("action-btn", "btn-active");
    addBtn.setOnAction(
        e ->
            StepPaletteDialog.show(getScene() != null ? getScene().getWindow() : null)
                .ifPresent(
                    step -> {
                      phase.getSteps().add(step);
                      onChanged.run();
                      refresh();
                    }));

    HBox toolbar = new HBox(addBtn);
    toolbar.setAlignment(Pos.CENTER_LEFT);
    getChildren().add(toolbar);

    List<Step> steps = phase.getSteps();
    if (steps.isEmpty()) {
      Label empty =
          new Label(
              "No steps yet. Click + Add Step, or use Macros on the Phases tab toolbar (above).");
      empty.setStyle("-fx-text-fill: #888888;");
      empty.setWrapText(true);
      StackPane center = new StackPane(empty);
      StackPane.setAlignment(empty, Pos.CENTER);
      VBox.setVgrow(center, Priority.ALWAYS);
      getChildren().add(center);
      return;
    }

    StepCardFactory freshFactory =
        new StepCardFactory(
            sentenceFormatter,
            () -> contextSupplier.get(),
            () -> getScene() != null ? getScene().getWindow() : null);

    for (int i = 0; i < steps.size(); i++) {
      final int topIndex = i;
      Step step = steps.get(i);
      StepCardFactory.TopLevelReorder reorder =
          new StepCardFactory.TopLevelReorder(
              topIndex,
              steps.size(),
              () -> moveStep(topIndex, -1),
              () -> moveStep(topIndex, 1));
      Node card =
          freshFactory.buildCard(step, 0, steps, topIndex, this::refresh, reorder);
      getChildren().add(card);
    }
  }

  private void moveStep(int index, int delta) {
    List<Step> list = phase.getSteps();
    int neighbor = index + delta;
    if (neighbor < 0 || neighbor >= list.size()) {
      return;
    }
    Collections.swap(list, index, neighbor);
    onChanged.run();
    refresh();
  }
}
