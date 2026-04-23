package oogasalad.view.screens;

import oogasalad.util.GameFileProvider;
import java.nio.file.Files;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Intermediate screen for authoring: create a new game from a template or edit an existing
 * definition file discovered under {@code data/games}.
 * 
 * @author Michael Setji
 */
public class AuthoringEntryScreen {

  private static final double LIST_PREF_HEIGHT = 220;
  private static final double ROOT_SPACING = 20;

  private final ResourceBundle uiText;

  public AuthoringEntryScreen(ResourceBundle uiText) {
    this.uiText = Objects.requireNonNull(uiText, "uiText");
  }

  /**
   * @param createNewGameHandler          opens the template picker
   * @param editExistingGameWithPathHandler receives absolute normalized path to a JSON file
   * @param generateWithLlmHandler        opens the LLM-assisted authoring dialog
   * @param returnToSplashHandler         returns to the splash screen
   */
  public Scene buildScene(
      Runnable createNewGameHandler,
      Consumer<String> editExistingGameWithPathHandler,
      Runnable generateWithLlmHandler,
      Runnable returnToSplashHandler,
      double requestedWidth,
      double requestedHeight
  ) {
    Objects.requireNonNull(createNewGameHandler, "createNewGameHandler");
    Objects.requireNonNull(editExistingGameWithPathHandler, "editExistingGameWithPathHandler");
    Objects.requireNonNull(generateWithLlmHandler, "generateWithLlmHandler");
    Objects.requireNonNull(returnToSplashHandler, "returnToSplashHandler");

    Label title = new Label(uiText.getString("authoringEntry.title"));
    title.getStyleClass().add("authoring-entry-title");

    Label subtitle = new Label(uiText.getString("authoringEntry.subtitle"));
    subtitle.getStyleClass().add("authoring-entry-subtitle");
    subtitle.setWrapText(true);

    Button createButton = new Button(uiText.getString("authoringEntry.createButton"));
    createButton.getStyleClass().addAll("action-btn", "btn-active");
    createButton.setMaxWidth(Double.MAX_VALUE);
    createButton.setOnAction(e -> createNewGameHandler.run());

    Button llmButton = new Button(
        uiText.containsKey("authoringEntry.llmButton")
            ? uiText.getString("authoringEntry.llmButton")
            : "Generate with AI\u2026");
    llmButton.getStyleClass().addAll("action-btn", "btn-active");
    llmButton.setMaxWidth(Double.MAX_VALUE);
    llmButton.setOnAction(e -> generateWithLlmHandler.run());

    Label pickLabel = new Label(uiText.getString("authoringEntry.pickLabel"));
    pickLabel.getStyleClass().add("authoring-entry-pick-label");

    ListView<String> fileList = new ListView<>();
    fileList.getItems().addAll(
        GameFileProvider.findAllAvailableGameConfigurations(GameFileProvider.GAMES_ROOT));
    fileList.setPrefHeight(LIST_PREF_HEIGHT);
    if (!fileList.getItems().isEmpty()) {
      fileList.getSelectionModel().selectFirst();
    }

    Button editButton = new Button(uiText.getString("authoringEntry.editButton"));
    editButton.getStyleClass().addAll("action-btn", "btn-place-bet");
    editButton.disableProperty().bind(
        fileList.getSelectionModel().selectedItemProperty().isNull());
    editButton.setOnAction(e -> {
      String relative = fileList.getSelectionModel().getSelectedItem();
      if (relative == null) {
        return;
      }
      var fullPath = GameFileProvider.resolveRelativeToGamesRoot(relative);
      if (!Files.isRegularFile(fullPath)) {
        return;
      }
      editExistingGameWithPathHandler.accept(fullPath.toString().replace('\\', '/'));
    });

    Button backButton = new Button(uiText.getString("authoringEntry.backButton"));
    backButton.getStyleClass().addAll("action-btn", "authoring-toolbar-btn");
    backButton.setOnAction(e -> returnToSplashHandler.run());

    VBox root = new VBox(ROOT_SPACING);
    root.setPadding(new Insets(40));
    root.setAlignment(Pos.TOP_CENTER);
    root.getStyleClass().add("authoring-entry-screen");
    VBox.setVgrow(fileList, Priority.ALWAYS);

    root.getChildren().addAll(
        title, subtitle, createButton, llmButton, pickLabel, fileList, editButton, backButton);

    return new Scene(root, requestedWidth, requestedHeight);
  }
}
