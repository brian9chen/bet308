package oogasalad.view.dialogs;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import oogasalad.util.GameFileProvider;
import oogasalad.env.EnvFile;
import oogasalad.model.ai.llm.LLMClient;
import oogasalad.model.ai.llm.LLMOptions;
import oogasalad.model.ai.llm.OpenAIClient;
import oogasalad.model.authoring.llm.AuthoringPromptBuilder;
import oogasalad.model.authoring.llm.AuthoringRequest;
import oogasalad.model.authoring.llm.AuthoringResult;
import oogasalad.model.authoring.llm.LLMAuthoringEngine;
import oogasalad.model.authoring.llm.LLMAuthoringException;

/**
 * Modal dialog driving LLM-assisted game authoring. User picks "from scratch" or "variation of
 * existing game", enters a prompt, and clicks Generate. On success the draft is saved under
 * {@link GameFileProvider#GAMES_ROOT}/llm-drafts/ and {@code onSuccess} is invoked with the
 * forward-slash normalized path so the caller can route the editor to it.
 *
 * @author Michael Lei
 */
public final class LLMAuthoringDialog {

  private static final int DEFAULT_AUTHORING_MAX_TOKENS = 16000;
  private static final int DEFAULT_AUTHORING_TIMEOUT_SECONDS = 600;
  private static final String DRAFTS_SUBDIR = "llm-drafts";
  private static final String EXAMPLE_GAME_RELATIVE = "default/blackjack.json";
  /** Streaming prompt asks the model to emit this line before the JSON object. */
  private static final String FINAL_JSON_MARKER = "FINAL_JSON:";

  private LLMAuthoringDialog() {}

  public static void show(Window owner, ResourceBundle uiText, Consumer<String> onSuccess) {
    Objects.requireNonNull(onSuccess, "onSuccess");

    Stage stage = new Stage();
    stage.initModality(Modality.WINDOW_MODAL);
    if (owner != null) {
      stage.initOwner(owner);
    }
    stage.setTitle(text(uiText, "llmAuthoring.windowTitle", "Generate Game with AI"));

    ToggleGroup modeGroup = new ToggleGroup();
    RadioButton scratchRadio =
        new RadioButton(text(uiText, "llmAuthoring.modeScratch", "From scratch"));
    RadioButton variationRadio =
        new RadioButton(text(uiText, "llmAuthoring.modeVariation", "Variation of existing game"));
    scratchRadio.setToggleGroup(modeGroup);
    variationRadio.setToggleGroup(modeGroup);
    scratchRadio.setSelected(true);

    ComboBox<String> gamePicker = new ComboBox<>();
    gamePicker.getItems().addAll(
        GameFileProvider.findAllAvailableGameConfigurations(GameFileProvider.GAMES_ROOT));
    gamePicker.setMaxWidth(Double.MAX_VALUE);
    gamePicker.disableProperty().bind(variationRadio.selectedProperty().not());
    if (!gamePicker.getItems().isEmpty()) {
      gamePicker.getSelectionModel().selectFirst();
    }

    TextArea promptArea = new TextArea();
    promptArea.setPromptText(
        text(uiText, "llmAuthoring.promptPlaceholder",
            "e.g. A 4-player trick-taking game with a trump suit"));
    promptArea.setWrapText(true);
    promptArea.setPrefRowCount(6);
    promptArea.setStyle("-fx-control-inner-background: white; -fx-text-fill: #1a1a2e;");

    CheckBox streamCheckbox = new CheckBox(
        text(uiText, "llmAuthoring.streamCheckbox", "Stream model output (show reasoning live)"));
    streamCheckbox.setWrapText(true);

    TextArea streamThinkingArea = new TextArea();
    streamThinkingArea.setEditable(false);
    streamThinkingArea.setWrapText(true);
    streamThinkingArea.setPrefRowCount(6);
    streamThinkingArea.setStyle("-fx-control-inner-background: #f0f4fa; -fx-text-fill: #1a1a2e;");
    streamThinkingArea.setPromptText(
        text(uiText, "llmAuthoring.streamThinkingPlaceholder",
            "Reasoning (THINK lines) streams here first."));
    ScrollPane thinkingScroll = new ScrollPane(streamThinkingArea);
    thinkingScroll.setFitToWidth(true);
    thinkingScroll.setPrefHeight(140);

    TextArea streamJsonArea = new TextArea();
    streamJsonArea.setEditable(false);
    streamJsonArea.setWrapText(true);
    streamJsonArea.setPrefRowCount(6);
    streamJsonArea.setStyle(
        "-fx-control-inner-background: #f8f8fa; -fx-text-fill: #1a1a2e; -fx-font-family: monospace;");
    streamJsonArea.setPromptText(
        text(uiText, "llmAuthoring.streamJsonPlaceholder",
            "Game JSON streams here after reasoning finishes."));
    ScrollPane jsonScroll = new ScrollPane(streamJsonArea);
    jsonScroll.setFitToWidth(true);
    jsonScroll.setPrefHeight(140);

    VBox streamPanel = new VBox(6,
        new Label(text(uiText, "llmAuthoring.streamThinkingLabel", "Reasoning")),
        thinkingScroll,
        new Label(text(uiText, "llmAuthoring.streamJsonLabel", "Game JSON")),
        jsonScroll);
    streamPanel.visibleProperty().bind(streamCheckbox.selectedProperty());
    streamPanel.managedProperty().bind(streamCheckbox.selectedProperty());

    Label status = new Label();
    status.setWrapText(true);
    ProgressIndicator spinner = new ProgressIndicator();
    spinner.setPrefSize(18, 18);
    spinner.setVisible(false);

    Button generateBtn =
        new Button(text(uiText, "llmAuthoring.generateButton", "Generate"));
    generateBtn.getStyleClass().addAll("action-btn", "btn-active");
    Button cancelBtn =
        new Button(text(uiText, "llmAuthoring.cancelButton", "Cancel"));
    cancelBtn.getStyleClass().addAll("action-btn", "authoring-toolbar-btn");
    cancelBtn.setOnAction(e -> stage.close());

    HBox buttonRow = new HBox(10, spinner, status, generateBtn, cancelBtn);
    buttonRow.setFillHeight(true);
    HBox.setHgrow(status, javafx.scene.layout.Priority.ALWAYS);

    VBox root = new VBox(10,
        new Label(text(uiText, "llmAuthoring.modeLabel", "Mode:")),
        scratchRadio,
        variationRadio,
        new Label(text(uiText, "llmAuthoring.baseGameLabel", "Base game:")),
        gamePicker,
        new Label(text(uiText, "llmAuthoring.promptLabel", "Describe the game you want:")),
        promptArea,
        streamCheckbox,
        streamPanel,
        buttonRow);
    root.setPadding(new Insets(20));

    generateBtn.setOnAction(e ->
        handleGenerate(
            stage, promptArea, variationRadio, gamePicker, streamCheckbox,
            streamThinkingArea, streamJsonArea,
            generateBtn, cancelBtn, spinner, status, uiText, onSuccess));

    Scene scene = new Scene(root, 580, 760);
    if (owner instanceof Stage ownerStage && ownerStage.getScene() != null) {
      scene.getStylesheets().addAll(ownerStage.getScene().getStylesheets());
    }
    stage.setScene(scene);
    stage.showAndWait();
  }

  private static void handleGenerate(
      Stage stage,
      TextArea promptArea,
      RadioButton variationRadio,
      ComboBox<String> gamePicker,
      CheckBox streamCheckbox,
      TextArea streamThinkingArea,
      TextArea streamJsonArea,
      Button generateBtn,
      Button cancelBtn,
      ProgressIndicator spinner,
      Label status,
      ResourceBundle uiText,
      Consumer<String> onSuccess) {

    String prompt = promptArea.getText() == null ? "" : promptArea.getText().trim();
    if (prompt.isEmpty()) {
      status.setText(text(uiText, "llmAuthoring.promptRequired",
          "Please describe the game you want."));
      return;
    }

    boolean variation = variationRadio.isSelected();
    String baseRelative = variation ? gamePicker.getSelectionModel().getSelectedItem() : null;
    if (variation && (baseRelative == null || baseRelative.isBlank())) {
      status.setText(text(uiText, "llmAuthoring.baseGameRequired",
          "Pick a base game to make a variation of."));
      return;
    }

    String apiKey = EnvFile.get("API_KEY");
    if (apiKey == null || apiKey.isBlank()) {
      showError(uiText,
          text(uiText, "llmAuthoring.missingApiKey",
              "API_KEY is not set. Add it to your .env file or system environment."));
      return;
    }

    String baseJson;
    try {
      baseJson = variation ? Files.readString(
          GameFileProvider.resolveRelativeToGamesRoot(baseRelative), StandardCharsets.UTF_8)
          : null;
    } catch (IOException ex) {
      showError(
          uiText,
          String.format(
              text(uiText, "llmAuthoring.baseGameReadFailed", "Failed to read base game: %s"),
              ex.getMessage()));
      return;
    }

    boolean stream = streamCheckbox.isSelected();
    if (stream) {
      streamThinkingArea.clear();
      streamJsonArea.clear();
    }
    Task<AuthoringResult> task =
        buildGenerationTask(apiKey, prompt, baseJson, stream, streamThinkingArea, streamJsonArea);

    generateBtn.setDisable(true);
    cancelBtn.setDisable(true);
    spinner.setVisible(true);
    status.setText(text(uiText, "llmAuthoring.generating",
        "Generating\u2026 this can take several minutes."));

    task.setOnSucceeded(ev -> {
      AuthoringResult result = task.getValue();
      String normalized = result.savedPath().toAbsolutePath().normalize()
          .toString().replace('\\', '/');
      stage.close();
      onSuccess.accept(normalized);
    });
    task.setOnFailed(ev -> {
      Throwable err = task.getException();
      String msg = err != null && err.getMessage() != null ? err.getMessage() : String.valueOf(err);
      Platform.runLater(() -> {
        generateBtn.setDisable(false);
        cancelBtn.setDisable(false);
        spinner.setVisible(false);
        status.setText("");
        showError(uiText, msg);
      });
    });

    Thread worker = new Thread(task, "llm-authoring-generate");
    worker.setDaemon(true);
    worker.start();
  }

  private static Task<AuthoringResult> buildGenerationTask(
      String apiKey,
      String prompt,
      String baseJson,
      boolean stream,
      TextArea streamThinkingArea,
      TextArea streamJsonArea) {
    return new Task<>() {
      private final StringBuilder streamBuffer = new StringBuilder();

      @Override
      protected AuthoringResult call() throws LLMAuthoringException {
        LLMClient client = new OpenAIClient(apiKey);
        AuthoringPromptBuilder promptBuilder = new AuthoringPromptBuilder(loadExampleGame());
        Path draftDir = GameFileProvider.GAMES_ROOT.resolve(DRAFTS_SUBDIR);
        LLMOptions options = LLMOptions.defaults()
            .withMaxTokens(DEFAULT_AUTHORING_MAX_TOKENS)
            .withTimeoutSeconds(DEFAULT_AUTHORING_TIMEOUT_SECONDS)
            .withStream(stream);
        LLMAuthoringEngine engine =
            new LLMAuthoringEngine(client, promptBuilder, draftDir, options);
        AuthoringRequest request = baseJson == null
            ? AuthoringRequest.fromScratch(prompt)
            : AuthoringRequest.variation(prompt, baseJson);
        if (stream) {
          return engine.generate(
              request,
              chunk -> {
                streamBuffer.append(chunk);
                String all = streamBuffer.toString();
                int split = all.indexOf(FINAL_JSON_MARKER);
                String thinking;
                String json;
                if (split < 0) {
                  thinking = all;
                  json = "";
                } else {
                  thinking = all.substring(0, split);
                  json = all.substring(split + FINAL_JSON_MARKER.length());
                }
                Platform.runLater(() -> {
                  streamThinkingArea.setText(thinking);
                  streamThinkingArea.positionCaret(thinking.length());
                  streamJsonArea.setText(json);
                  streamJsonArea.positionCaret(json.length());
                });
              });
        }
        return engine.generate(request);
      }
    };
  }

  private static String loadExampleGame() {
    try {
      Path example = GameFileProvider.GAMES_ROOT.resolve(EXAMPLE_GAME_RELATIVE);
      if (Files.isRegularFile(example)) {
        return Files.readString(example, StandardCharsets.UTF_8);
      }
    } catch (IOException ignored) {
      // fall through
    }
    return null;
  }

  private static void showError(ResourceBundle uiText, String message) {
    Alert alert = new Alert(Alert.AlertType.ERROR);
    alert.setTitle(text(uiText, "llmAuthoring.errorTitle", "Generation failed"));
    alert.setHeaderText(null);
    alert.setContentText(message);
    alert.showAndWait();
  }

  private static String text(ResourceBundle bundle, String key, String fallback) {
    if (bundle != null && bundle.containsKey(key)) {
      return bundle.getString(key);
    }
    return fallback;
  }
}
