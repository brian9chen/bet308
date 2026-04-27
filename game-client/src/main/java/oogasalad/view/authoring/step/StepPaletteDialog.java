package oogasalad.view.authoring.step;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Accordion;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import oogasalad.model.authoring.Step;

/**
 * Modal window that lists palette entries by category. Choosing a row closes the window and
 * returns the new step.
 *
 * @author Andrew Li
 */
public final class StepPaletteDialog {

  private StepPaletteDialog() {}

  /**
   * Shows the add-step palette and blocks until the user picks an entry or cancels.
   *
   * @param owner the window that owns this dialog, or null for application-modal behavior
   * @return the chosen step, or empty if the user cancelled
   */
  public static Optional<Step> show(Window owner) {
    AtomicReference<Step> chosen = new AtomicReference<>();
    Stage stage = new Stage();
    if (owner != null) {
      stage.initOwner(owner);
      stage.initModality(Modality.WINDOW_MODAL);
    } else {
      stage.initModality(Modality.APPLICATION_MODAL);
    }
    stage.setTitle("Add Step");

    LinkedHashMap<String, List<StepPalette.Entry>> categories = StepPalette.categories();
    Accordion accordion = new Accordion();
    for (var cat : categories.entrySet()) {
      VBox rows = new VBox(6);
      rows.setPadding(new Insets(4, 8, 8, 8));
      for (StepPalette.Entry entry : cat.getValue()) {
        Button row = new Button(entry.label());
        row.setMaxWidth(Double.MAX_VALUE);
        row.setOnAction(
            e -> {
              chosen.set(entry.create());
              stage.close();
            });
        rows.getChildren().add(row);
      }
      TitledPane pane = new TitledPane(cat.getKey(), rows);
      pane.setExpanded(false);
      accordion.getPanes().add(pane);
    }
    if (!accordion.getPanes().isEmpty()) {
      accordion.setExpandedPane(accordion.getPanes().get(0));
    }

    ScrollPane scroll = new ScrollPane(accordion);
    scroll.setFitToWidth(true);
    scroll.setStyle("-fx-background-color: transparent;");
    VBox.setVgrow(scroll, Priority.ALWAYS);

    Button cancel = new Button("Cancel");
    cancel.setOnAction(e -> stage.close());
    HBox bottom = new HBox(cancel);
    bottom.setAlignment(Pos.CENTER_RIGHT);
    bottom.setPadding(new Insets(8));

    Label hint =
        new Label("Pick a template. You can adjust details with Edit on the sentence card.");
    hint.setWrapText(true);
    hint.setStyle("-fx-text-fill: #555555;");

    VBox top = new VBox(6, hint);
    top.setPadding(new Insets(8, 12, 0, 12));

    BorderPane root = new BorderPane();
    root.setTop(top);
    root.setCenter(scroll);
    root.setBottom(bottom);
    BorderPane.setMargin(scroll, new Insets(0, 12, 0, 12));

    Scene scene = new Scene(root, 440, 520);
    stage.setScene(scene);
    stage.setMinWidth(360);
    stage.setMinHeight(320);
    stage.showAndWait();
    return Optional.ofNullable(chosen.get());
  }
}
