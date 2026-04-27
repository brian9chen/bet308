package oogasalad.view.authoring;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import oogasalad.model.authoring.GameMeta;
import oogasalad.model.authoring.MacroScopes;

/**
 * Authoring panel for game metadata (name, description, player counts, category).
 *
 * @author Michael Lei
 * @author Lydia Jung
 */
public class MetaPanel extends VBox {

  private final TextField nameField = new TextField();
  private final TextArea descriptionField = new TextArea();
  private final Spinner<Integer> minPlayersSpinner =
      new Spinner<>(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 20, 2));
  private final Spinner<Integer> maxPlayersSpinner =
      new Spinner<>(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 20, 8));
  private final ComboBox<String> categoryBox = new ComboBox<>();
  private final TextField iconField = new TextField();

  public MetaPanel() {
    getStyleClass().add("authoring-panel");
    setPadding(new Insets(20));
    setSpacing(16);

    categoryBox.getItems().addAll("casino", "shedding", "matching", "general");
    categoryBox.setValue("general");
    descriptionField.setPrefRowCount(3);
    descriptionField.setWrapText(true);
    minPlayersSpinner.setEditable(true);
    maxPlayersSpinner.setEditable(true);

    GridPane grid = new GridPane();
    grid.setHgap(12);
    grid.setVgap(10);
    grid.getStyleClass().add("authoring-grid");

    int row = 0;
    grid.addRow(row++, label("Game Name", "authoring.tutorial.meta.gameName"), nameField);
    grid.addRow(
        row++, label("Description", "authoring.tutorial.meta.description"), descriptionField);
    grid.addRow(
        row++, label("Min Players", "authoring.tutorial.meta.minPlayers"), minPlayersSpinner);
    grid.addRow(
        row++, label("Max Players", "authoring.tutorial.meta.maxPlayers"), maxPlayersSpinner);
    grid.addRow(row++, label("Category", "authoring.tutorial.meta.category"), categoryBox);
    grid.addRow(
        row++, label("Icon Filename", "authoring.tutorial.meta.iconFilename"), iconField);

    nameField.setPromptText("e.g. Texas Hold'em");
    iconField.setPromptText("e.g. poker.png");

    Label heading = new Label("Game Information");
    heading.getStyleClass().add("authoring-heading");
    AuthoringTutorial.register(heading, "authoring.tutorial.meta.heading");

    getChildren().addAll(heading, grid);
  }

  /** Tab-scoped macros from {@code macros/meta/}; reserved for future meta presets. */
  public void installMacros(Runnable markDirty) {
    HBox bar = new HBox(8, AuthoringMacroMenu.create(MacroScopes.META, p -> {}));
    bar.setAlignment(Pos.CENTER_LEFT);
    getChildren().add(0, bar);
  }

  public void load(GameMeta meta) {
    if (meta == null) {
      return;
    }
    nameField.setText(meta.name() != null ? meta.name() : "");
    descriptionField.setText(meta.description() != null ? meta.description() : "");
    minPlayersSpinner.getValueFactory().setValue(meta.minPlayers());
    maxPlayersSpinner.getValueFactory().setValue(meta.maxPlayers());
    categoryBox.setValue(meta.category() != null ? meta.category() : "general");
    iconField.setText(meta.icon() != null ? meta.icon() : "");
  }

  public GameMeta build() {
    return new GameMeta(
        nameField.getText().trim(),
        descriptionField.getText().trim(),
        minPlayersSpinner.getValue(),
        maxPlayersSpinner.getValue(),
        categoryBox.getValue(),
        iconField.getText().isBlank() ? null : iconField.getText().trim());
  }

  private static Label label(String text, String tutorialBundleKey) {
    Label l = new Label(text);
    l.getStyleClass().add("authoring-label");
    AuthoringTutorial.register(l, tutorialBundleKey);
    return l;
  }
}
