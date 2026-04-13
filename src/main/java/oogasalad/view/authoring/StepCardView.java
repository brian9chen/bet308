package oogasalad.view.authoring;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import oogasalad.model.authoring.Phase;
import oogasalad.model.authoring.Step;
import oogasalad.model.sentence.StepSentenceFormatter;

/**
 * Shows each top-level step in a phase as a plain-English sentence card. Steps can be reordered
 * with move up and down on each card. Nested steps inside If, ForEach, or While are still reordered
 * only through the full step editor dialog until a future inline editor exists.
 */
public class StepCardView extends VBox {

  private static final String CARD_BORDER =
      "-fx-border-color: #cccccc; -fx-border-radius: 4; -fx-background-radius: 4; -fx-padding: 8;";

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
      Label empty = new Label("No steps yet. Click + Add Step to open the palette.");
      empty.setStyle("-fx-text-fill: #888888;");
      empty.setWrapText(true);
      StackPane center = new StackPane(empty);
      StackPane.setAlignment(empty, Pos.CENTER);
      VBox.setVgrow(center, Priority.ALWAYS);
      getChildren().add(center);
      return;
    }

    for (int i = 0; i < steps.size(); i++) {
      final int index = i;
      Step step = steps.get(i);
      HBox card = new HBox(8);
      card.setAlignment(Pos.CENTER_LEFT);
      card.setStyle(CARD_BORDER);

      Label sentence = new Label(sentenceFormatter.formatStepSummary(step));
      sentence.setWrapText(true);
      HBox.setHgrow(sentence, Priority.ALWAYS);

      Button moveUpBtn = new Button("\u25B2");
      moveUpBtn.getStyleClass().add("action-btn");
      moveUpBtn.setTooltip(new Tooltip("Move up"));
      moveUpBtn.setDisable(index == 0);
      moveUpBtn.setOnAction(e -> moveStep(index, -1));

      Button moveDownBtn = new Button("\u25BC");
      moveDownBtn.getStyleClass().add("action-btn");
      moveDownBtn.setTooltip(new Tooltip("Move down"));
      moveDownBtn.setDisable(index >= steps.size() - 1);
      moveDownBtn.setOnAction(e -> moveStep(index, 1));

      Button editBtn = new Button("Edit");
      editBtn.setOnAction(e -> openEditDialog(index));

      Button deleteBtn = new Button("Delete");
      deleteBtn.setOnAction(e -> confirmDelete(index, sentenceFormatter.formatStepSummary(step)));

      card.getChildren()
          .addAll(sentence, moveUpBtn, moveDownBtn, editBtn, deleteBtn);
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

  private void openEditDialog(int index) {
    Step step = phase.getSteps().get(index);

    Dialog<ButtonType> dialog = new Dialog<>();
    dialog.setTitle("Edit Step");
    dialog.setHeaderText(null);
    dialog.setResizable(false);

    ButtonType okType = new ButtonType("OK", ButtonBar.ButtonData.OK_DONE);
    ButtonType cancelType = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
    dialog.getDialogPane().getButtonTypes().setAll(okType, cancelType);

    StepEditorPanel editor = new StepEditorPanel();
    editor.setContextSupplier(contextSupplier);

    List<Step> latest = new ArrayList<>();
    latest.add(step);
    editor.loadSteps(latest, list -> {
      latest.clear();
      latest.addAll(list);
    });

    DialogPane pane = dialog.getDialogPane();
    pane.setContent(editor);
    pane.setPrefWidth(600);

    dialog.showAndWait()
        .filter(r -> r == okType)
        .ifPresent(
            r -> {
              if (!latest.isEmpty()) {
                phase.setStep(index, latest.get(0));
                onChanged.run();
                refresh();
              }
            });
  }

  private void confirmDelete(int index, String fullSentence) {
    Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
    alert.setHeaderText("Delete step?");
    String excerpt = fullSentence.length() > 80 ? fullSentence.substring(0, 80) + "…" : fullSentence;
    alert.setContentText(excerpt);

    alert.showAndWait()
        .filter(r -> r == ButtonType.OK)
        .ifPresent(
            r -> {
              phase.removeStep(index);
              onChanged.run();
              refresh();
            });
  }
}
