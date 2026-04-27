package oogasalad.view.authoring.step;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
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
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import oogasalad.model.authoring.Step;
import oogasalad.model.sentence.StepSentenceFormatter;

/**
 * Builds sentence-card nodes for steps, including nested bodies for control-flow steps. Stateless
 * aside from formatter and editor context references supplied at construction.
 *
 * @author Andrew Li
 */
public final class StepCardFactory {

  private static final int TRUNCATED_NEST_V_SPACING = 2;
  private static final int HEADER_ROW_H_GAP = 8;
  private static final double ROW_PAD_V = 4;
  private static final double ROW_PAD_H = 8;
  private static final double DEPTH_INDENT = 24;
  private static final int BORDER_RADIUS = 4;

  private final StepSentenceFormatter formatter;
  private final Supplier<StepEditorContext> contextSupplier;
  private final Supplier<Window> windowSupplier;

  /**
   * Creates a factory that will open dialogs on the given window when possible.
   *
   * @param formatter produces header and summary text
   * @param contextSupplier supplies step editor dropdown context
   * @param windowSupplier supplies the owning window for modality, may return null
   */
  public StepCardFactory(
      StepSentenceFormatter formatter,
      Supplier<StepEditorContext> contextSupplier,
      Supplier<Window> windowSupplier) {
    this.formatter = Objects.requireNonNull(formatter, "formatter");
    this.contextSupplier =
        Objects.requireNonNull(contextSupplier, "contextSupplier");
    this.windowSupplier = windowSupplier != null ? windowSupplier : () -> null;
  }

  /**
   * Move actions for the top-level phase list only. When null, no reorder buttons are shown.
   *
   * @param index index of this step in the phase list
   * @param size total number of top-level steps
   * @param onMoveUp swaps with the previous sibling
   * @param onMoveDown swaps with the next sibling
   */
  public record TopLevelReorder(int index, int size, Runnable onMoveUp, Runnable onMoveDown) {}

  /**
   * Builds a card or nested group for one step. Control-flow steps render a header row plus nested
   * cards up to depth 2 inside bodies; at depth 3 and beyond, bodies are replaced by a short grey
   * hint line.
   *
   * @param step the step to render
   * @param depth 0 for phase top-level, increases inside nested bodies
   * @param owningList the list that contains this step and receives edits or removal
   * @param indexInOwner index of this step in owningList
   * @param onMutated run after a successful edit or delete
   * @param topLevelReorder when non-null and depth is 0, adds move-up and move-down buttons
   * @return a region tree rooted at an HBox or VBox
   */
  public Node buildCard(
      Step step,
      int depth,
      List<Step> owningList,
      int indexInOwner,
      Runnable onMutated,
      TopLevelReorder topLevelReorder) {
    return switch (step) {
      case Step.If i -> buildIf(i, depth, owningList, indexInOwner, onMutated, topLevelReorder);
      case Step.While w -> buildWhile(w, depth, owningList, indexInOwner, onMutated, topLevelReorder);
      case Step.ForEach f ->
          buildForEach(f, depth, owningList, indexInOwner, onMutated, topLevelReorder);
      case Step.Action _, Step.Call _ ->
          buildLeafCard(step, depth, owningList, indexInOwner, onMutated, topLevelReorder);
    };
  }

  private Node buildIf(
      Step.If ifStep,
      int depth,
      List<Step> owningList,
      int indexInOwner,
      Runnable onMutated,
      TopLevelReorder topLevelReorder) {

    if (depth >= 3) {
      return buildTruncatedControlFlow(ifStep, depth, owningList, indexInOwner, onMutated, topLevelReorder);
    }

    VBox column = new VBox(TRUNCATED_NEST_V_SPACING);
    column.getChildren()
        .add(buildHeaderRow(ifStep, depth, owningList, indexInOwner, onMutated, topLevelReorder));

    for (int i = 0; i < ifStep.getThenSteps().size(); i++) {
      Step child = ifStep.getThenSteps().get(i);
      column.getChildren()
          .add(
              buildCard(
                  child,
                  depth + 1,
                  ifStep.getThenSteps(),
                  i,
                  onMutated,
                  null));
    }

    if (!ifStep.getElseSteps().isEmpty()) {
      Label elseSep = new Label("  else");
      elseSep.setStyle("-fx-text-fill: #888888;");
      elseSep.setPadding(new Insets(2, 0, 2, depth * 24 + 8));
      column.getChildren().add(elseSep);

      for (int i = 0; i < ifStep.getElseSteps().size(); i++) {
        Step child = ifStep.getElseSteps().get(i);
        column.getChildren()
            .add(
                buildCard(
                    child,
                    depth + 1,
                    ifStep.getElseSteps(),
                    i,
                    onMutated,
                    null));
      }
    }

    return column;
  }

  private Node buildWhile(
      Step.While whileStep,
      int depth,
      List<Step> owningList,
      int indexInOwner,
      Runnable onMutated,
      TopLevelReorder topLevelReorder) {

    if (depth >= 3) {
      return buildTruncatedControlFlow(
          whileStep, depth, owningList, indexInOwner, onMutated, topLevelReorder);
    }

    VBox column = new VBox(TRUNCATED_NEST_V_SPACING);
    column.getChildren()
        .add(
            buildHeaderRow(
                whileStep, depth, owningList, indexInOwner, onMutated, topLevelReorder));

    List<Step> body = whileStep.getBodySteps();
    for (int i = 0; i < body.size(); i++) {
      Step child = body.get(i);
      column.getChildren().add(buildCard(child, depth + 1, body, i, onMutated, null));
    }
    return column;
  }

  private Node buildForEach(
      Step.ForEach forEach,
      int depth,
      List<Step> owningList,
      int indexInOwner,
      Runnable onMutated,
      TopLevelReorder topLevelReorder) {

    if (depth >= 3) {
      return buildTruncatedControlFlow(
          forEach, depth, owningList, indexInOwner, onMutated, topLevelReorder);
    }

    VBox column = new VBox(TRUNCATED_NEST_V_SPACING);
    column.getChildren()
        .add(
            buildHeaderRow(
                forEach, depth, owningList, indexInOwner, onMutated, topLevelReorder));

    List<Step> body = forEach.getBodySteps();
    for (int i = 0; i < body.size(); i++) {
      Step child = body.get(i);
      column.getChildren().add(buildCard(child, depth + 1, body, i, onMutated, null));
    }
    return column;
  }

  private Node buildTruncatedControlFlow(
      Step step,
      int depth,
      List<Step> owningList,
      int indexInOwner,
      Runnable onMutated,
      TopLevelReorder topLevelReorder) {
    VBox column = new VBox(TRUNCATED_NEST_V_SPACING);
    column.getChildren()
        .add(buildHeaderRow(step, depth, owningList, indexInOwner, onMutated, topLevelReorder));
    column.getChildren().add(furtherNestingLabel(depth));
    return column;
  }

  private static Label furtherNestingLabel(int depth) {
    Label label = new Label("(further nesting — use Edit to view)");
    label.setStyle("-fx-text-fill: #888888;");
    label.setWrapText(true);
    label.setPadding(new Insets(
        ROW_PAD_V, ROW_PAD_H, ROW_PAD_V, (depth + 1) * DEPTH_INDENT + ROW_PAD_H));
    return label;
  }

  private Node buildLeafCard(
      Step step,
      int depth,
      List<Step> owningList,
      int indexInOwner,
      Runnable onMutated,
      TopLevelReorder topLevelReorder) {
    return buildHeaderRow(step, depth, owningList, indexInOwner, onMutated, topLevelReorder);
  }

  private HBox buildHeaderRow(
      Step step,
      int depth,
      List<Step> owningList,
      int indexInOwner,
      Runnable onMutated,
      TopLevelReorder topLevelReorder) {
    HBox row = new HBox(HEADER_ROW_H_GAP);
    row.setAlignment(Pos.CENTER_LEFT);
    String borderColor = depth == 0 ? "#cccccc" : "#e0e0e0";
    row.setStyle(
        "-fx-border-color: "
            + borderColor
            + "; -fx-border-radius: "
            + BORDER_RADIUS
            + "; -fx-background-radius: "
            + BORDER_RADIUS
            + ";");
    row.setPadding(new Insets(ROW_PAD_V, ROW_PAD_H, ROW_PAD_V, depth * DEPTH_INDENT + ROW_PAD_H));

    Label sentence = new Label(formatter.formatHeader(step));
    sentence.setWrapText(true);
    HBox.setHgrow(sentence, Priority.ALWAYS);

    if (topLevelReorder != null) {
      Button moveUpBtn = new Button("\u25B2");
      moveUpBtn.getStyleClass().add("action-btn");
      moveUpBtn.setTooltip(new Tooltip("Move up"));
      moveUpBtn.setDisable(topLevelReorder.index() == 0);
      moveUpBtn.setOnAction(e -> topLevelReorder.onMoveUp().run());

      Button moveDownBtn = new Button("\u25BC");
      moveDownBtn.getStyleClass().add("action-btn");
      moveDownBtn.setTooltip(new Tooltip("Move down"));
      moveDownBtn.setDisable(topLevelReorder.index() >= topLevelReorder.size() - 1);
      moveDownBtn.setOnAction(e -> topLevelReorder.onMoveDown().run());

      row.getChildren().addAll(sentence, moveUpBtn, moveDownBtn);
    } else {
      row.getChildren().add(sentence);
    }

    Button editBtn = new Button("Edit");
    editBtn.setOnAction(e -> openEditDialog(step, owningList, indexInOwner, onMutated));

    Button deleteBtn = new Button("Delete");
    deleteBtn.setOnAction(
        e -> confirmDelete(step, owningList, indexInOwner, onMutated));

    row.getChildren().addAll(editBtn, deleteBtn);
    return row;
  }

  private void openEditDialog(
      Step step, List<Step> owningList, int indexInOwner, Runnable onMutated) {
    Dialog<ButtonType> dialog = new Dialog<>();
    dialog.setTitle("Edit Step");
    dialog.setHeaderText(null);
    dialog.setResizable(false);
    Window w = windowSupplier.get();
    if (w != null) {
      dialog.initOwner(w);
    }

    ButtonType okType = new ButtonType("OK", ButtonBar.ButtonData.OK_DONE);
    ButtonType cancelType = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
    dialog.getDialogPane().getButtonTypes().setAll(okType, cancelType);

    StepEditorPanel editor = new StepEditorPanel();
    editor.setContextSupplier(contextSupplier);

    List<Step> latest = new ArrayList<>();
    latest.add(step);
    editor.loadSteps(
        latest,
        list -> {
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
                owningList.set(indexInOwner, latest.get(0));
                onMutated.run();
              }
            });
  }

  private void confirmDelete(
      Step step, List<Step> owningList, int indexInOwner, Runnable onMutated) {
    Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
    alert.initOwner(windowSupplier.get());
    alert.setHeaderText("Delete step?");
    String full = formatter.formatHeader(step);
    String excerpt = full.length() > 80 ? full.substring(0, 80) + "…" : full;
    alert.setContentText(excerpt);

    alert.showAndWait()
        .filter(r -> r == ButtonType.OK)
        .ifPresent(
            r -> {
              owningList.remove(indexInOwner);
              onMutated.run();
            });
  }
}
