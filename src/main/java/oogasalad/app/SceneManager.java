package oogasalad.app;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.ResourceBundle;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.layout.GridPane;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.Duration;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.config.GameDefinitionLoader;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;
import oogasalad.view.authoring.AuthoringView;
import oogasalad.view.board.AuthoredTableView;
import oogasalad.view.board.GameView;

/**
 * Owns the Stage; swaps scenes (splash -> game).
 *
 * @author Allen Yao
 */
public class SceneManager {

  private static final double SCENE_WIDTH = 1280;
  private static final double SCENE_HEIGHT = 960;
  private static final double CARD_WIDTH = 72;
  private static final String DEFAULT_UI_BUNDLE = "i18n.English";
  private static final List<Integer> DEFAULT_CHIP_DENOMINATIONS = List.of(100, 50, 10, 1);
  private static final int MAX_VISIBLE_CHIPS = 18;

  private final Stage primaryStage;
  private ResourceBundle uiText;

  // Chip betting state — persists across panel rebuilds within a single game
  private final List<Integer> selectedChipHistory = new ArrayList<>();
  private final Map<Integer, Integer> pendingChipCounts = new LinkedHashMap<>();
  private final Map<Integer, Integer> availableChipCounts = new LinkedHashMap<>();
  private final Map<Integer, Integer> feltChipCounts = new LinkedHashMap<>();
  private int chipCurrentBet;
  private boolean chipInventoryInitialized;

  /**
   * Creates a scene manager for the app's primary stage.
   *
   * @param primaryStage stage used to display all scenes
   */
  public SceneManager(Stage primaryStage) {
    this.primaryStage = Objects.requireNonNull(primaryStage, "primaryStage");
    this.uiText = ResourceBundle.getBundle(DEFAULT_UI_BUNDLE);
  }

  /**
   * Shows the splash scene where the user picks a game definition to play.
   */
  public void showSplash() {
    SplashScreen splash = new SplashScreen(uiText);
    Scene splashScene = splash.buildScene(
        this::showAuthoredGame,
        this::setLanguageBundle,
        this::showAuthoring,
        SCENE_WIDTH,
        SCENE_HEIGHT
    );
    applySharedStyling(splashScene);
    primaryStage.setTitle(uiText.getString("window.title.app"));
    primaryStage.setMinWidth(SCENE_WIDTH * 0.75);
    primaryStage.setMinHeight(SCENE_HEIGHT * 0.75);
    primaryStage.setScene(splashScene);
    primaryStage.show();
  }

  private void setLanguageBundle(String bundleName) {
    uiText = ResourceBundle.getBundle(bundleName);
    primaryStage.setTitle(uiText.getString("window.title.app"));
  }

  private void applySharedStyling(Scene scene) {
    var css = getClass().getResource("/css/game.css");
    if (css != null) {
      scene.getStylesheets().add(css.toExternalForm());
    }
  }

  /**
   * Shows the authoring environment, optionally loading an existing game definition.
   *
   * @param definitionPath path to existing game JSON, or null to create a new game
   */
  public void showAuthoring(String definitionPath) {
    AuthoringView authoringView = new AuthoringView(
        this::showAuthoredGame,
        this::showSplash);

    if (definitionPath != null) {
      try {
        GameDefinitionLoader loader = new GameDefinitionLoader();
        GameDefinition definition = loader.load(Path.of(definitionPath));
        authoringView.loadDefinition(definition, Path.of(definitionPath));
      } catch (IOException e) {
        throw new RuntimeException("Failed to load game for editing: " + definitionPath, e);
      }
    }

    Scene authoringScene = new Scene(authoringView, SCENE_WIDTH, SCENE_HEIGHT);
    applySharedStyling(authoringScene);
    primaryStage.setTitle(uiText.getString("authoring.windowTitle"));
    primaryStage.setScene(authoringScene);
  }

  /**
   * Shows an authored game loaded from a JSON game definition file.
   *
   * @param definitionPath path to the game definition JSON
   */
  public void showAuthoredGame(String definitionPath) {
    try {
      // Reset chip state for new game
      selectedChipHistory.clear();
      pendingChipCounts.clear();
      availableChipCounts.clear();
      feltChipCounts.clear();
      chipCurrentBet = 0;
      chipInventoryInitialized = false;
      for (int d : DEFAULT_CHIP_DENOMINATIONS) {
        pendingChipCounts.put(d, 0);
        availableChipCounts.put(d, 0);
        feltChipCounts.put(d, 0);
      }

      GameDefinitionLoader loader = new GameDefinitionLoader();
      GameDefinition definition = loader.load(Path.of(definitionPath));
      String playerName = uiText.getString("player.you");
      AuthoredGameEngine engine =
          new AuthoredGameEngine(definition, List.of(playerName), new Random());

      AuthoredTableView tableView = new AuthoredTableView(engine.gameState(), CARD_WIDTH, playerName);

      VBox actionPanel = new VBox(12);
      actionPanel.setAlignment(Pos.CENTER);
      actionPanel.setPadding(new Insets(14, 20, 14, 20));
      actionPanel.getStyleClass().add("action-panel");

      engine.addStateListener(gs -> {
        tableView.refresh(gs);
        updateDynamicPanel(engine, actionPanel, playerName);
      });

      engine.setPhaseTransitionScheduler((phaseName, startPhase) -> {
        long delay = "resolution".equals(phaseName) ? 1200L
            : "cleanup".equals(phaseName) ? 2500L : 0L;
        if (delay > 0) {
          PauseTransition pause = new PauseTransition(Duration.millis(delay));
          pause.setOnFinished(e -> startPhase.run());
          pause.play();
        } else {
          startPhase.run();
        }
      });

      engine.setActionDelayScheduler(continuation -> {
        PauseTransition pause = new PauseTransition(Duration.millis(400));
        pause.setOnFinished(e -> continuation.run());
        pause.play();
      });

      GameView root = new GameView(tableView, actionPanel);
      Scene gameScene = new Scene(root, SCENE_WIDTH, SCENE_HEIGHT);
      applySharedStyling(gameScene);

      primaryStage.setTitle(Path.of(definitionPath).getFileName().toString());
      primaryStage.setScene(gameScene);

      engine.start();

    } catch (IOException e) {
      throw new RuntimeException("Failed to load game definition: " + definitionPath, e);
    }
  }

  @SuppressWarnings("unchecked")
  private void updateDynamicPanel(
      AuthoredGameEngine engine, VBox actionPanel, String playerId) {
    actionPanel.getChildren().clear();

    if (!engine.isAwaitingInput() || !playerId.equals(engine.pendingPlayerId())) {
      return;
    }

    List<String> actions = engine.allowedActions();
    if (actions == null || actions.isEmpty()) {
      return;
    }

    Map<String, Object> inputsMeta = engine.pendingActionInputs();

    HBox buttonRow = new HBox(10);
    buttonRow.setAlignment(Pos.CENTER);

    for (String actionName : actions) {
      List<Map<String, Object>> inputs = null;
      if (inputsMeta != null && inputsMeta.containsKey(actionName)) {
        inputs = (List<Map<String, Object>>) inputsMeta.get(actionName);
      }

      if (inputs != null && hasNumberInput(inputs)) {
        actionPanel.getChildren().add(
            buildInlineNumberControls(engine, actionName, inputs));
      } else {
        Button btn = new Button(formatActionLabel(actionName));
        btn.getStyleClass().addAll("action-btn", "btn-active");
        btn.setMinWidth(110);

        List<Map<String, Object>> dialogInputs = inputs;
        btn.setOnAction(e -> {
          if ("exit".equals(actionName)) {
            showSplash();
            return;
          }
          if (dialogInputs != null) {
            handleActionWithDialogs(engine, actionName, dialogInputs);
          } else {
            engine.handleAction(actionName, null);
          }
        });

        buttonRow.getChildren().add(btn);
      }
    }

    if (!buttonRow.getChildren().isEmpty()) {
      actionPanel.getChildren().add(buttonRow);
    }
  }

  private boolean hasNumberInput(List<Map<String, Object>> inputs) {
    for (Map<String, Object> input : inputs) {
      if ("number".equals(String.valueOf(input.get("type")))) {
        return true;
      }
    }
    return false;
  }

  private VBox buildInlineNumberControls(
      AuthoredGameEngine engine, String actionName, List<Map<String, Object>> inputs) {

    Map<String, Object> numberInput = null;
    for (Map<String, Object> input : inputs) {
      if ("number".equals(String.valueOf(input.get("type")))) {
        numberInput = input;
        break;
      }
    }

    String inputName = String.valueOf(numberInput.get("name"));
    int minVal = toInt(numberInput.get("min"), 1);
    int maxVal = toInt(numberInput.get("max"), 1000);

    // Sync chip inventory with player balance
    String playerId = engine.pendingPlayerId();
    if (playerId != null) {
      int balance = engine.gameState().player(playerId).balance();
      int committed = engine.gameState().player(playerId).currentBet();
      updateChipState(balance, committed);
    }

    // Bet amount label
    Label betAmountLabel = new Label(String.valueOf(chipCurrentBet));
    betAmountLabel.getStyleClass().add("bet-label");
    betAmountLabel.setId("bet-amount-label");

    // Chip breakdown label
    Label chipBreakdownLabel = new Label(formatChipBreakdown());
    chipBreakdownLabel.getStyleClass().add("chip-count-label");

    // Inventory label
    Label inventoryLabel = new Label(formatInventoryLabel());
    inventoryLabel.getStyleClass().add("chip-count-label");

    // Placed chips pane
    FlowPane pendingChipsPane = new FlowPane(10, 6);
    pendingChipsPane.getStyleClass().add("placed-chip-area");
    pendingChipsPane.setAlignment(Pos.CENTER_LEFT);
    pendingChipsPane.setPrefWrapLength(450);
    renderPendingChips(pendingChipsPane, false);

    // Felt display
    Label feltLabel = new Label(uiText.getString("action.onFelt"));
    feltLabel.getStyleClass().add("bet-label");
    Label feltAmountLabel = new Label(String.valueOf(feltChipCounts.values().stream()
        .mapToInt(Integer::intValue).sum() > 0 ? formatFeltAmount() : "0"));
    feltAmountLabel.getStyleClass().add("bet-label");
    FlowPane feltChipsPane = new FlowPane(10, 6);
    feltChipsPane.getStyleClass().add("placed-chip-area");
    feltChipsPane.setAlignment(Pos.CENTER_LEFT);
    feltChipsPane.setPrefWrapLength(450);
    renderFeltChips(feltChipsPane);

    Runnable refreshAll = () -> {
      betAmountLabel.setText(String.valueOf(chipCurrentBet));
      chipBreakdownLabel.setText(formatChipBreakdown());
      inventoryLabel.setText(formatInventoryLabel());
      renderPendingChips(pendingChipsPane, false);
    };

    // Chip tray buttons
    HBox chipTray = new HBox(10);
    chipTray.setAlignment(Pos.CENTER_LEFT);
    chipTray.getStyleClass().add("chip-tray");

    for (int denomination : DEFAULT_CHIP_DENOMINATIONS) {
      int remaining = availableChipCounts.getOrDefault(denomination, 0)
          - pendingChipCounts.getOrDefault(denomination, 0);
      Button chipBtn = new Button(denomination + "\nx" + remaining);
      chipBtn.getStyleClass().add("chip-btn");
      chipBtn.setStyle(chipStyleForValue(denomination));
      chipBtn.setDisable(remaining <= 0 || chipCurrentBet + denomination > maxVal);
      chipBtn.setOnAction(e -> {
        if (chipCurrentBet + denomination > maxVal || !hasAvailableChip(denomination)) {
          return;
        }
        selectedChipHistory.add(denomination);
        pendingChipCounts.merge(denomination, 1, Integer::sum);
        chipCurrentBet += denomination;
        refreshAll.run();
        // Animate latest chip
        if (!pendingChipsPane.getChildren().isEmpty()) {
          animatePlacedChip(
              (Label) pendingChipsPane.getChildren().get(
                  pendingChipsPane.getChildren().size() - 1));
          animateBetAmountPulse(betAmountLabel);
        }
        // Refresh chip button states
        updateChipTrayButtons(chipTray, maxVal, refreshAll, pendingChipsPane, betAmountLabel);
      });
      chipTray.getChildren().add(chipBtn);
    }

    // Undo button
    Button undoBtn = new Button(uiText.getString("action.undoChip"));
    undoBtn.getStyleClass().addAll("action-btn", "btn-undo-chip");
    undoBtn.setDisable(selectedChipHistory.isEmpty());
    undoBtn.setOnAction(e -> {
      if (!selectedChipHistory.isEmpty()) {
        int removed = selectedChipHistory.remove(selectedChipHistory.size() - 1);
        pendingChipCounts.computeIfPresent(removed, (k, v) -> Math.max(v - 1, 0));
        chipCurrentBet -= removed;
        refreshAll.run();
        updateChipTrayButtons(chipTray, maxVal, refreshAll, pendingChipsPane, betAmountLabel);
        undoBtn.setDisable(selectedChipHistory.isEmpty());
      }
    });

    // Clear button
    Button clearBtn = new Button(uiText.getString("action.clearBet"));
    clearBtn.getStyleClass().addAll("action-btn", "btn-clear-bet");
    clearBtn.setDisable(selectedChipHistory.isEmpty());
    clearBtn.setOnAction(e -> {
      clearPendingChipSelection();
      refreshAll.run();
      updateChipTrayButtons(chipTray, maxVal, refreshAll, pendingChipsPane, betAmountLabel);
      undoBtn.setDisable(true);
      clearBtn.setDisable(true);
    });

    // Exchange button
    Button exchangeBtn = new Button(uiText.getString("action.exchangeChips"));
    exchangeBtn.getStyleClass().addAll("action-btn", "btn-exchange-chips");
    exchangeBtn.setDisable(!selectedChipHistory.isEmpty());
    exchangeBtn.setOnAction(e -> {
      openExchangeDialog();
      refreshAll.run();
      updateChipTrayButtons(chipTray, maxVal, refreshAll, pendingChipsPane, betAmountLabel);
    });

    // Place Bet button
    Button submitBtn = new Button(formatActionLabel(actionName));
    submitBtn.getStyleClass().addAll("action-btn", "btn-place-bet");
    submitBtn.setOnAction(e -> {
      if (chipCurrentBet < minVal || chipCurrentBet > maxVal) {
        triggerBetErrorAnimation(betAmountLabel);
        return;
      }
      // Move pending to felt
      for (int denom : DEFAULT_CHIP_DENOMINATIONS) {
        feltChipCounts.put(denom, pendingChipCounts.getOrDefault(denom, 0));
      }
      int betAmount = chipCurrentBet;
      clearPendingChipSelection();
      engine.handleAction(actionName, Map.of(inputName, betAmount));
    });

    // Layout
    Label yourBetLabel = new Label(uiText.getString("action.yourBet"));
    yourBetLabel.getStyleClass().add("bet-label");
    HBox headerRow = new HBox(10, yourBetLabel, betAmountLabel, undoBtn, clearBtn,
        exchangeBtn, submitBtn);
    headerRow.setAlignment(Pos.CENTER_LEFT);

    HBox feltHeaderRow = new HBox(10, feltLabel, feltAmountLabel);
    feltHeaderRow.setAlignment(Pos.CENTER_LEFT);

    VBox container = new VBox(8, inventoryLabel, headerRow, chipTray, chipBreakdownLabel,
        pendingChipsPane, feltHeaderRow, feltChipsPane);
    container.setAlignment(Pos.CENTER_LEFT);
    return container;
  }

  private void updateChipTrayButtons(HBox chipTray, int maxVal, Runnable refreshAll,
      FlowPane pendingChipsPane, Label betAmountLabel) {
    int idx = 0;
    for (int denomination : DEFAULT_CHIP_DENOMINATIONS) {
      if (idx >= chipTray.getChildren().size()) {
        break;
      }
      Button btn = (Button) chipTray.getChildren().get(idx);
      int remaining = availableChipCounts.getOrDefault(denomination, 0)
          - pendingChipCounts.getOrDefault(denomination, 0);
      btn.setText(denomination + "\nx" + remaining);
      btn.setDisable(remaining <= 0 || chipCurrentBet + denomination > maxVal);
      idx++;
    }
  }

  private void updateChipState(int playerBalance, int committedBet) {
    int normalizedBalance = Math.max(playerBalance, 0);
    boolean balanceChanged = !chipInventoryInitialized || normalizedBalance != currentChipBalance();

    if (balanceChanged) {
      Map<Integer, Integer> nextAvailable = decomposeStackAmount(normalizedBalance);
      for (int denomination : DEFAULT_CHIP_DENOMINATIONS) {
        availableChipCounts.put(denomination, nextAvailable.getOrDefault(denomination, 0));
      }
      if (chipInventoryInitialized && !selectionFitsInventory()) {
        clearPendingChipSelection();
      }
    }
    chipInventoryInitialized = true;
  }

  private int currentChipBalance() {
    return availableChipCounts.values().stream()
        .mapToInt(Integer::intValue).sum()
        * DEFAULT_CHIP_DENOMINATIONS.stream().mapToInt(Integer::intValue).sum();
  }

  private boolean selectionFitsInventory() {
    for (int denomination : DEFAULT_CHIP_DENOMINATIONS) {
      if (pendingChipCounts.getOrDefault(denomination, 0)
          > availableChipCounts.getOrDefault(denomination, 0)) {
        return false;
      }
    }
    return true;
  }

  private void clearPendingChipSelection() {
    selectedChipHistory.clear();
    pendingChipCounts.replaceAll((k, v) -> 0);
    chipCurrentBet = 0;
  }

  private boolean hasAvailableChip(int denomination) {
    int available = availableChipCounts.getOrDefault(denomination, 0);
    int selected = pendingChipCounts.getOrDefault(denomination, 0);
    return available > selected;
  }

  private void renderPendingChips(FlowPane pane, boolean animate) {
    pane.getChildren().clear();
    int startIndex = Math.max(0, selectedChipHistory.size() - MAX_VISIBLE_CHIPS);
    for (int i = startIndex; i < selectedChipHistory.size(); i++) {
      Label chip = createPlacedChip(selectedChipHistory.get(i));
      pane.getChildren().add(chip);
    }
  }

  private void renderFeltChips(FlowPane pane) {
    pane.getChildren().clear();
    int rendered = 0;
    for (int denomination : DEFAULT_CHIP_DENOMINATIONS) {
      int count = feltChipCounts.getOrDefault(denomination, 0);
      for (int i = 0; i < count && rendered < MAX_VISIBLE_CHIPS; i++) {
        pane.getChildren().add(createPlacedChip(denomination));
        rendered++;
      }
    }
  }

  private Label createPlacedChip(int denomination) {
    Label chip = new Label(String.valueOf(denomination));
    chip.getStyleClass().add("placed-chip");
    chip.setStyle(chipStyleForValue(denomination));
    return chip;
  }

  private void animatePlacedChip(Label chip) {
    chip.setOpacity(0.0);
    chip.setTranslateY(-14);
    chip.setScaleX(0.82);
    chip.setScaleY(0.82);

    FadeTransition fade = new FadeTransition(Duration.millis(170), chip);
    fade.setFromValue(0.0);
    fade.setToValue(1.0);

    TranslateTransition drop = new TranslateTransition(Duration.millis(170), chip);
    drop.setFromY(-14);
    drop.setToY(0);

    ScaleTransition pop = new ScaleTransition(Duration.millis(170), chip);
    pop.setFromX(0.82);
    pop.setFromY(0.82);
    pop.setToX(1.0);
    pop.setToY(1.0);

    new ParallelTransition(fade, drop, pop).play();
  }

  private void animateBetAmountPulse(Label label) {
    ScaleTransition pulse = new ScaleTransition(Duration.millis(120), label);
    pulse.setFromX(1.0);
    pulse.setFromY(1.0);
    pulse.setToX(1.08);
    pulse.setToY(1.08);
    pulse.setCycleCount(2);
    pulse.setAutoReverse(true);
    pulse.play();
  }

  private void triggerBetErrorAnimation(Label betAmountLabel) {
    if (!betAmountLabel.getStyleClass().contains("field-error")) {
      betAmountLabel.getStyleClass().add("field-error");
    }
    TranslateTransition shake = new TranslateTransition(Duration.millis(70), betAmountLabel);
    shake.setFromX(-4);
    shake.setToX(4);
    shake.setCycleCount(4);
    shake.setAutoReverse(true);
    shake.play();
  }

  private String formatChipBreakdown() {
    if (selectedChipHistory.isEmpty()) {
      return uiText.getString("action.chipBreakdownPrefix") + " -";
    }
    List<String> parts = new ArrayList<>();
    for (int denomination : DEFAULT_CHIP_DENOMINATIONS) {
      int count = pendingChipCounts.getOrDefault(denomination, 0);
      if (count > 0) {
        parts.add(denomination + "x" + count);
      }
    }
    return uiText.getString("action.chipBreakdownPrefix") + " " + String.join("  ", parts);
  }

  private String formatInventoryLabel() {
    List<String> parts = new ArrayList<>();
    for (int denomination : DEFAULT_CHIP_DENOMINATIONS) {
      int count = availableChipCounts.getOrDefault(denomination, 0);
      parts.add(denomination + "x" + count);
    }
    return uiText.getString("action.chipsAvailablePrefix") + " " + String.join("  ", parts);
  }

  private String formatFeltAmount() {
    int total = 0;
    for (int denomination : DEFAULT_CHIP_DENOMINATIONS) {
      total += denomination * feltChipCounts.getOrDefault(denomination, 0);
    }
    return String.valueOf(total);
  }

  private Map<Integer, Integer> decomposeStackAmount(int amount) {
    Map<Integer, Integer> counts = new LinkedHashMap<>();
    for (int denomination : DEFAULT_CHIP_DENOMINATIONS) {
      counts.put(denomination, 0);
    }
    int remaining = Math.max(amount, 0);
    if (remaining == 0) {
      return counts;
    }

    // Ensure at least one chip of each denomination if affordable
    int minimumOneEachCost = DEFAULT_CHIP_DENOMINATIONS.stream().mapToInt(Integer::intValue).sum();
    if (remaining >= minimumOneEachCost) {
      for (int denomination : DEFAULT_CHIP_DENOMINATIONS) {
        counts.put(denomination, 1);
        remaining -= denomination;
      }
    }

    // Fill remaining greedily from largest to smallest
    for (int denomination : DEFAULT_CHIP_DENOMINATIONS) {
      int extra = remaining / denomination;
      counts.put(denomination, counts.get(denomination) + extra);
      remaining -= extra * denomination;
    }
    return counts;
  }

  private void openExchangeDialog() {
    if (!selectedChipHistory.isEmpty()) {
      return;
    }

    List<Integer> exchangeableSources = DEFAULT_CHIP_DENOMINATIONS.stream()
        .filter(d -> availableChipCounts.getOrDefault(d, 0) > 0)
        .filter(d -> DEFAULT_CHIP_DENOMINATIONS.stream().anyMatch(other -> other < d))
        .toList();
    if (exchangeableSources.isEmpty()) {
      return;
    }

    Stage dialog = new Stage();
    dialog.initModality(Modality.APPLICATION_MODAL);
    dialog.setTitle(uiText.getString("action.exchangeWindowTitle"));

    VBox root = new VBox(8);
    root.setPadding(new Insets(12));
    root.getStyleClass().add("action-panel");

    ComboBox<Integer> sourceSelector = new ComboBox<>();
    sourceSelector.getItems().addAll(exchangeableSources);
    sourceSelector.getSelectionModel().selectFirst();

    Spinner<Integer> quantitySpinner = new Spinner<>();
    quantitySpinner.setEditable(true);

    GridPane targetGrid = new GridPane();
    targetGrid.setHgap(10);
    targetGrid.setVgap(6);

    Label valueLabel = new Label();
    valueLabel.getStyleClass().add("chip-count-label");

    Button applyButton = new Button(uiText.getString("action.exchangeApply"));
    Button cancelButton = new Button(uiText.getString("action.exchangeCancel"));
    applyButton.getStyleClass().addAll("action-btn", "btn-exchange-chips");
    cancelButton.getStyleClass().add("action-btn");

    HBox actionButtons = new HBox(10, applyButton, cancelButton);
    actionButtons.setAlignment(Pos.CENTER_RIGHT);

    Map<Integer, Spinner<Integer>> targetSpinners = new LinkedHashMap<>();
    Runnable rebuildTargets = () -> rebuildExchangeTargets(
        sourceSelector.getValue(), quantitySpinner, targetGrid, targetSpinners,
        valueLabel, applyButton);
    sourceSelector.valueProperty().addListener((obs, o, n) -> rebuildTargets.run());
    quantitySpinner.valueProperty().addListener((obs, o, n) ->
        updateExchangeValueAndApply(
            sourceSelector.getValue(), quantitySpinner.getValue(),
            targetSpinners, valueLabel, applyButton));

    cancelButton.setOnAction(e -> dialog.close());
    applyButton.setOnAction(e -> {
      applyExchange(sourceSelector.getValue(), quantitySpinner.getValue(), targetSpinners);
      dialog.close();
    });

    root.getChildren().addAll(
        new Label(uiText.getString("action.exchangeFrom")), sourceSelector,
        new Label(uiText.getString("action.exchangeQuantity")), quantitySpinner,
        new Label(uiText.getString("action.exchangeTargets")), targetGrid,
        valueLabel, actionButtons);

    rebuildTargets.run();
    Scene scene = new Scene(root, 420, 360);
    dialog.setScene(scene);
    dialog.showAndWait();
  }

  private void rebuildExchangeTargets(int sourceDenom, Spinner<Integer> quantitySpinner,
      GridPane targetGrid, Map<Integer, Spinner<Integer>> targetSpinners,
      Label valueLabel, Button applyButton) {
    int maxQty = availableChipCounts.getOrDefault(sourceDenom, 0);
    quantitySpinner.setValueFactory(
        new SpinnerValueFactory.IntegerSpinnerValueFactory(1, maxQty, 1));
    targetGrid.getChildren().clear();
    targetSpinners.clear();

    int row = 0;
    for (int denom : DEFAULT_CHIP_DENOMINATIONS) {
      if (denom >= sourceDenom) {
        continue;
      }
      Label label = new Label(String.valueOf(denom));
      Spinner<Integer> spinner = new Spinner<>(0, Math.max(sourceDenom * maxQty, 1), 0);
      spinner.setEditable(true);
      spinner.valueProperty().addListener((obs, o, n) ->
          updateExchangeValueAndApply(sourceDenom, quantitySpinner.getValue(),
              targetSpinners, valueLabel, applyButton));
      targetSpinners.put(denom, spinner);
      targetGrid.addRow(row++, label, spinner);
    }
    updateExchangeValueAndApply(sourceDenom, quantitySpinner.getValue(),
        targetSpinners, valueLabel, applyButton);
  }

  private void updateExchangeValueAndApply(int sourceDenom, int sourceQty,
      Map<Integer, Spinner<Integer>> targetSpinners, Label valueLabel, Button applyButton) {
    int required = sourceDenom * sourceQty;
    int targetValue = targetSpinners.entrySet().stream()
        .mapToInt(e -> e.getKey() * e.getValue().getValue())
        .sum();
    valueLabel.setText(uiText.getString("action.exchangeValue") + " " + targetValue + " / " + required);
    applyButton.setDisable(required <= 0 || targetValue != required || targetSpinners.isEmpty());
  }

  private void applyExchange(int sourceDenom, int sourceQty,
      Map<Integer, Spinner<Integer>> targetSpinners) {
    availableChipCounts.merge(sourceDenom, -sourceQty, Integer::sum);
    for (Map.Entry<Integer, Spinner<Integer>> entry : targetSpinners.entrySet()) {
      int qty = entry.getValue().getValue();
      if (qty > 0) {
        availableChipCounts.merge(entry.getKey(), qty, Integer::sum);
      }
    }
  }

  private String chipStyleForValue(int value) {
    String color = chipColorForValue(value);
    return "-fx-background-color: " + color + "; "
        + "-fx-text-fill: white; "
        + "-fx-font-weight: bold; "
        + "-fx-border-color: rgba(255,255,255,0.45); "
        + "-fx-border-width: 2px; "
        + "-fx-border-radius: 999; "
        + "-fx-background-radius: 999;";
  }

  private String chipColorForValue(int value) {
    if (value < 5) {
      return "#5c6bc0";
    }
    if (value < 20) {
      return "#26a69a";
    }
    if (value < 100) {
      return "#fb8c00";
    }
    if (value < 500) {
      return "#8e24aa";
    }
    return "#c62828";
  }

  @SuppressWarnings("unchecked")
  private void handleActionWithDialogs(
      AuthoredGameEngine engine, String actionName, List<Map<String, Object>> inputs) {
    Map<String, Object> data = new HashMap<>();

    for (Map<String, Object> inputDef : inputs) {
      String name = String.valueOf(inputDef.get("name"));
      String type = String.valueOf(inputDef.get("type"));
      String label = inputDef.containsKey("label") ? String.valueOf(inputDef.get("label")) : name;

      if ("card".equals(type)) {
        String zoneId = resolveZone(engine, inputDef);
        String filter = inputDef.containsKey("filter")
            ? String.valueOf(inputDef.get("filter")) : null;
        Map<String, String> cardChoices = buildCardChoices(engine, zoneId, filter);
        if (cardChoices.isEmpty()) {
          continue;
        }
        List<String> displayNames = new java.util.ArrayList<>(cardChoices.keySet());
        ChoiceDialog<String> dialog = new ChoiceDialog<>(displayNames.getFirst(), displayNames);
        dialog.setTitle(formatActionLabel(actionName));
        dialog.setHeaderText(label);
        dialog.setContentText("Choose:");
        styleDialog(dialog);

        Optional<String> result = dialog.showAndWait();
        if (result.isEmpty()) {
          return;
        }
        data.put(name, cardChoices.get(result.get()));
      } else {
        List<String> choices = resolveInputChoices(engine, type);
        if (choices.isEmpty()) {
          continue;
        }

        ChoiceDialog<String> dialog = new ChoiceDialog<>(choices.getFirst(), choices);
        dialog.setTitle(formatActionLabel(actionName));
        dialog.setHeaderText(label);
        dialog.setContentText("Choose:");
        styleDialog(dialog);

        Optional<String> result = dialog.showAndWait();
        if (result.isEmpty()) {
          return;
        }
        data.put(name, result.get());
      }
    }

    engine.handleAction(actionName, data);
  }

  private String resolveZone(AuthoredGameEngine engine, Map<String, Object> inputDef) {
    String zone = String.valueOf(inputDef.getOrDefault("zone", "hand"));
    String playerId = engine.pendingPlayerId();
    zone = zone.replace("$player.id", playerId);
    zone = zone.replace("$currentPlayer", playerId);
    return zone;
  }

  private Map<String, String> buildCardChoices(
      AuthoredGameEngine engine, String zoneId, String filter) {
    Map<String, String> choices = new java.util.LinkedHashMap<>();
    if (!engine.gameState().hasZone(zoneId)) {
      return choices;
    }
    GameState gs = engine.gameState();
    ExpressionEvaluator eval = engine.evaluator();

    for (var ci : gs.zone(zoneId).cards()) {
      var template = gs.getCardTemplate(ci.cardTypeId());
      if (filter != null && template != null) {
        Object oldSuit = gs.getVariable("_cardSuit");
        Object oldRank = gs.getVariable("_cardRank");
        Object oldColor = gs.getVariable("_cardColor");
        gs.setVariable("_cardSuit", template.suit());
        gs.setVariable("_cardRank", template.rank());
        gs.setVariable("_cardColor", template.color());
        boolean pass = eval.evaluateBoolean(filter);
        gs.setVariable("_cardSuit", oldSuit);
        gs.setVariable("_cardRank", oldRank);
        gs.setVariable("_cardColor", oldColor);
        if (!pass) {
          continue;
        }
      }
      String display = template != null ? template.name() : ci.cardTypeId();
      choices.put(display + " (" + ci.instanceId() + ")", ci.instanceId());
    }
    return choices;
  }

  private List<String> resolveInputChoices(AuthoredGameEngine engine, String type) {
    return switch (type) {
      case "player" -> engine.gameState().turnOrder().stream()
          .filter(id -> !id.equals(engine.pendingPlayerId()))
          .toList();
      case "rank" -> engine.gameState().definition().cardTypes().values().stream()
          .map(ct -> ct.rank())
          .distinct()
          .toList();
      case "color" -> engine.gameState().definition().cardTypes().values().stream()
          .map(ct -> ct.suit())
          .filter(s -> !"Wild".equals(s))
          .distinct()
          .toList();
      default -> List.of();
    };
  }

  private int toInt(Object value, int fallback) {
    if (value instanceof Number n) {
      return n.intValue();
    }
    if (value instanceof String s) {
      try {
        return Integer.parseInt(s);
      } catch (NumberFormatException e) {
        return fallback;
      }
    }
    return fallback;
  }

  private void styleDialog(Dialog<?> dialog) {
    dialog.getDialogPane().getStylesheets().addAll(
        primaryStage.getScene().getStylesheets());
  }

  private String formatActionLabel(String actionName) {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < actionName.length(); i++) {
      char c = actionName.charAt(i);
      if (i == 0) {
        sb.append(Character.toUpperCase(c));
      } else if (Character.isUpperCase(c)) {
        sb.append(' ').append(c);
      } else {
        sb.append(c);
      }
    }
    return sb.toString();
  }
}
