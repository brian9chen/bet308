package oogasalad.app.poker;

import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import oogasalad.model.player.BankrollTracker;

/**
 * Configuration screen for single-player Texas Hold'em. Lets the player choose AI count,
 * blind sizes, and starting stack with bankroll validation.
 *
 * @author Brian Chen
 */
public class PokerConfigView {

  private static final int GRID_HGAP = 14;
  private static final int GRID_VGAP = 12;

  private final ResourceBundle uiText;
  private final BankrollTracker bankroll;

  private Label errorLabel;
  private Button startButton;

  public PokerConfigView(ResourceBundle uiText, BankrollTracker bankroll) {
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    this.bankroll = Objects.requireNonNull(bankroll, "bankroll");
  }

  /**
   * Builds the poker configuration scene.
   *
   * @param onStart called with the validated config when the player clicks Start
   * @param onBack  called when the player clicks Back
   * @param width   scene width
   * @param height  scene height
   * @return constructed scene
   */
  public Scene buildScene(
      Consumer<PokerGameConfig> onStart, Runnable onBack, double width, double height) {
    Objects.requireNonNull(onStart, "onStart");
    Objects.requireNonNull(onBack, "onBack");

    Label title = new Label(resolve("poker.config.title", "Game Setup"));
    title.getStyleClass().add("game-select-title");

    Label subtitle = new Label(
        resolve("poker.config.subtitle", "Configure your Texas Hold'em table"));
    subtitle.getStyleClass().add("game-select-subtitle");

    Label bankrollDisplay = new Label(
        resolve("poker.config.bankroll", "Bankroll") + ": " + bankroll.getBankroll());
    bankrollDisplay.getStyleClass().add("config-bankroll-label");

    ComboBox<Integer> aiCountBox = new ComboBox<>();
    for (int i = PokerGameConfig.MIN_AI; i <= PokerGameConfig.MAX_AI; i++) {
      aiCountBox.getItems().add(i);
    }
    aiCountBox.setValue(PokerGameConfig.DEFAULT_AI_COUNT);
    aiCountBox.getStyleClass().add("config-combo");

    TextField smallBlindField = createNumericField(
        String.valueOf(PokerGameConfig.DEFAULT_SMALL_BLIND));
    TextField bigBlindField = createNumericField(
        String.valueOf(PokerGameConfig.DEFAULT_BIG_BLIND));
    TextField stackField = createNumericField(
        String.valueOf(PokerGameConfig.DEFAULT_STARTING_STACK));

    smallBlindField.textProperty().addListener((obs, oldVal, newVal) -> {
      int sb = parsePositiveInt(newVal, 0);
      if (sb > 0 && parsePositiveInt(bigBlindField.getText(), 0) < sb * 2) {
        bigBlindField.setText(String.valueOf(sb * 2));
      }
      validateForm(aiCountBox, smallBlindField, bigBlindField, stackField);
    });
    bigBlindField.textProperty().addListener(
        (obs, o, n) -> validateForm(aiCountBox, smallBlindField, bigBlindField, stackField));
    stackField.textProperty().addListener(
        (obs, o, n) -> validateForm(aiCountBox, smallBlindField, bigBlindField, stackField));
    aiCountBox.valueProperty().addListener(
        (obs, o, n) -> validateForm(aiCountBox, smallBlindField, bigBlindField, stackField));

    GridPane grid = new GridPane();
    grid.setHgap(GRID_HGAP);
    grid.setVgap(GRID_VGAP);
    grid.setAlignment(Pos.CENTER);

    grid.add(configLabel("poker.config.aiCount", "AI Opponents"), 0, 0);
    grid.add(aiCountBox, 1, 0);
    grid.add(configLabel("poker.config.smallBlind", "Small Blind"), 0, 1);
    grid.add(smallBlindField, 1, 1);
    grid.add(configLabel("poker.config.bigBlind", "Big Blind"), 0, 2);
    grid.add(bigBlindField, 1, 2);
    grid.add(configLabel("poker.config.startingStack", "Starting Stack"), 0, 3);
    grid.add(stackField, 1, 3);

    errorLabel = new Label();
    errorLabel.getStyleClass().add("config-error-label");
    errorLabel.setVisible(false);
    errorLabel.setManaged(false);

    startButton = new Button(resolve("poker.config.start", "Start Game"));
    startButton.getStyleClass().addAll("action-btn", "btn-place-bet");
    startButton.setOnAction(e -> {
      PokerGameConfig config = buildConfig(aiCountBox, smallBlindField, bigBlindField, stackField);
      if (config != null) {
        onStart.accept(config);
      }
    });

    Button backButton = new Button(resolve("gameselect.back", "\u2190 Back"));
    backButton.getStyleClass().addAll("action-btn", "back-btn");
    backButton.setOnAction(e -> onBack.run());

    HBox buttons = new HBox(16, backButton, startButton);
    buttons.setAlignment(Pos.CENTER);

    VBox root = new VBox(14, title, subtitle, bankrollDisplay, grid, errorLabel, buttons);
    root.setAlignment(Pos.CENTER);
    root.setPadding(new Insets(30));
    root.getStyleClass().add("poker-config-screen");

    validateForm(aiCountBox, smallBlindField, bigBlindField, stackField);

    return new Scene(root, width, height);
  }

  private void validateForm(
      ComboBox<Integer> aiCountBox, TextField sbField, TextField bbField, TextField stackField) {
    String error = findValidationError(aiCountBox, sbField, bbField, stackField);
    boolean valid = error == null;
    if (startButton != null) {
      startButton.setDisable(!valid);
    }
    if (errorLabel != null) {
      errorLabel.setText(valid ? "" : error);
      errorLabel.setVisible(!valid);
      errorLabel.setManaged(!valid);
    }
    markFieldError(sbField, false);
    markFieldError(bbField, false);
    markFieldError(stackField, false);
    if (!valid) {
      highlightBadFields(sbField, bbField, stackField);
    }
  }

  private String findValidationError(
      ComboBox<Integer> aiCountBox, TextField sbField, TextField bbField, TextField stackField) {
    int sb = parsePositiveInt(sbField.getText(), 0);
    int bb = parsePositiveInt(bbField.getText(), 0);
    int stack = parsePositiveInt(stackField.getText(), 0);

    if (sb <= 0) {
      return resolve("poker.config.error.sbPositive", "Small blind must be a positive number");
    }
    if (bb < sb) {
      return resolve("poker.config.error.bbGeqSb", "Big blind must be \u2265 small blind");
    }
    if (stack < bb) {
      return resolve("poker.config.error.stackGeqBb", "Starting stack must be \u2265 big blind");
    }
    if (stack > bankroll.getBankroll()) {
      return resolve("poker.config.error.bankroll",
          "Starting stack exceeds your bankroll (" + bankroll.getBankroll() + ")");
    }
    return null;
  }

  private void highlightBadFields(TextField sbField, TextField bbField, TextField stackField) {
    int sb = parsePositiveInt(sbField.getText(), 0);
    int bb = parsePositiveInt(bbField.getText(), 0);
    int stack = parsePositiveInt(stackField.getText(), 0);
    if (sb <= 0) {
      markFieldError(sbField, true);
    }
    if (bb < sb) {
      markFieldError(bbField, true);
    }
    if (stack < bb || stack > bankroll.getBankroll()) {
      markFieldError(stackField, true);
    }
  }

  private PokerGameConfig buildConfig(
      ComboBox<Integer> aiCountBox, TextField sbField, TextField bbField, TextField stackField) {
    try {
      return new PokerGameConfig(
          aiCountBox.getValue(),
          parsePositiveInt(sbField.getText(), 0),
          parsePositiveInt(bbField.getText(), 0),
          parsePositiveInt(stackField.getText(), 0));
    } catch (IllegalArgumentException e) {
      showError(e.getMessage());
      return null;
    }
  }

  private void showError(String msg) {
    if (errorLabel != null) {
      errorLabel.setText(msg);
      errorLabel.setVisible(true);
      errorLabel.setManaged(true);
    }
  }

  private Label configLabel(String key, String fallback) {
    Label lbl = new Label(resolve(key, fallback));
    lbl.getStyleClass().add("config-label");
    return lbl;
  }

  private TextField createNumericField(String defaultValue) {
    TextField field = new TextField(defaultValue);
    field.getStyleClass().add("config-field");
    field.setPrefColumnCount(8);
    field.textProperty().addListener((obs, oldVal, newVal) -> {
      if (!newVal.matches("\\d*")) {
        field.setText(oldVal);
      }
    });
    return field;
  }

  private static void markFieldError(TextField field, boolean error) {
    if (error) {
      if (!field.getStyleClass().contains("field-error")) {
        field.getStyleClass().add("field-error");
      }
    } else {
      field.getStyleClass().remove("field-error");
    }
  }

  private static int parsePositiveInt(String text, int fallback) {
    if (text == null || text.isBlank()) {
      return fallback;
    }
    try {
      return Integer.parseInt(text.trim());
    } catch (NumberFormatException e) {
      return fallback;
    }
  }

  private String resolve(String key, String fallback) {
    return uiText.containsKey(key) ? uiText.getString(key) : fallback;
  }
}
