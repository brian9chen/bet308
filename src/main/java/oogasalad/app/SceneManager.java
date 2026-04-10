package oogasalad.app;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.ResourceBundle;
import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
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

  private static final double CHIP_FLOW_HGAP = 10;
  private static final double CHIP_FLOW_VGAP = 6;
  private static final double CHIP_FLOW_WRAP = 450;

  private final Stage primaryStage;
  private ResourceBundle uiText;

  private final ChipBettingModel chipBetting = new ChipBettingModel();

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
        GameDefinition definition = getDefinitionFromPath(definitionPath);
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
      chipBetting.reset();
      GameDefinition definition = getDefinitionFromPath(definitionPath);
      String playerName = uiText.getString("player.you");
      AuthoredGameEngine engine =
          new AuthoredGameEngine(definition, List.of(playerName), new Random());

      AuthoredTableView tableView = new AuthoredTableView(engine.gameState(), CARD_WIDTH, playerName);
      VBox actionPanel = createActionPanel();

      attachAuthoredGameStateHandling(engine, tableView, actionPanel, playerName);
      configureEngineDelays(engine);

      GameView root = new GameView(tableView, actionPanel);
      Scene gameScene = new Scene(root, SCENE_WIDTH, SCENE_HEIGHT);
      applySharedStyling(gameScene);

      primaryStage.setTitle(fileNameFromPath(definitionPath));
      primaryStage.setScene(gameScene);

      engine.start();

    } catch (IOException e) {
      throw new RuntimeException("Failed to load game definition: " + definitionPath, e);
    }
  }

  private static VBox createActionPanel() {
    VBox actionPanel = new VBox(12);
    actionPanel.setAlignment(Pos.CENTER);
    actionPanel.setPadding(new Insets(14, 20, 14, 20));
    actionPanel.getStyleClass().add("action-panel");
    return actionPanel;
  }

  private void attachAuthoredGameStateHandling(
      AuthoredGameEngine engine,
      AuthoredTableView tableView,
      VBox actionPanel,
      String playerName) {
    engine.addStateListener(gs -> {
      var playerState = gs.player(playerName);
      chipBetting.updateChipState(playerState.balance(), playerState.currentBet());
      tableView.refresh(gs);
      updateDynamicPanel(engine, actionPanel, playerName);
    });
  }

  private void configureEngineDelays(AuthoredGameEngine engine) {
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
  }

  private GameDefinition getDefinitionFromPath(String definitionPath) throws IOException {
    GameDefinitionLoader loader = new GameDefinitionLoader();
    return loader.load(Path.of(definitionPath));
  }

  private static String fileNameFromPath(String definitionPath) {
    return Path.of(definitionPath).getFileName().toString();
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

      if (inputs != null && findFirstNumberInput(inputs) != null) {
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

  private Map<String, Object> findFirstNumberInput(List<Map<String, Object>> inputs) {
    for (Map<String, Object> input : inputs) {
      if ("number".equals(String.valueOf(input.get("type")))) {
        return input;
      }
    }
    return null;
  }

  private VBox buildInlineNumberControls(
      AuthoredGameEngine engine, String actionName, List<Map<String, Object>> inputs) {

    Map<String, Object> numberInput = Objects.requireNonNull(findFirstNumberInput(inputs));

    String inputName = String.valueOf(numberInput.get("name"));
    int minVal = toInt(numberInput.get("min"), 1);
    int maxVal = toInt(numberInput.get("max"), 1000);

    Label betAmountLabel = new Label(String.valueOf(chipBetting.getChipCurrentBet()));
    betAmountLabel.getStyleClass().add("bet-label");
    betAmountLabel.setId("bet-amount-label");

    Label chipBreakdownLabel = new Label(chipBetting.formatChipBreakdown(uiText));
    chipBreakdownLabel.getStyleClass().add("chip-count-label");

    Label inventoryLabel = new Label(chipBetting.formatInventoryLabel(uiText));
    inventoryLabel.getStyleClass().add("chip-count-label");

    FlowPane pendingChipsPane = createChipFlowPane();
    renderPendingChips(pendingChipsPane);

    Label feltLabel = new Label(uiText.getString("action.onFelt"));
    feltLabel.getStyleClass().add("bet-label");
    Label feltAmountLabel = new Label(
        String.valueOf(chipBetting.hasNonZeroFeltTotal() ? chipBetting.formatFeltAmount() : "0"));
    feltAmountLabel.getStyleClass().add("bet-label");
    FlowPane feltChipsPane = createChipFlowPane();
    renderFeltChips(feltChipsPane);

    Runnable refreshAll = () -> {
      betAmountLabel.setText(String.valueOf(chipBetting.getChipCurrentBet()));
      chipBreakdownLabel.setText(chipBetting.formatChipBreakdown(uiText));
      inventoryLabel.setText(chipBetting.formatInventoryLabel(uiText));
      renderPendingChips(pendingChipsPane);
    };

    HBox chipTray = new HBox(10);
    chipTray.setAlignment(Pos.CENTER_LEFT);
    chipTray.getStyleClass().add("chip-tray");

    for (int denomination : ChipBettingModel.DEFAULT_CHIP_DENOMINATIONS) {
      int remaining = chipBetting.remainingInTray(denomination);
      Button chipBtn = new Button(denomination + "\nx" + remaining);
      chipBtn.getStyleClass().add("chip-btn");
      chipBtn.setStyle(ChipBettingModel.chipStyleForValue(denomination));
      chipBtn.setDisable(remaining <= 0 || chipBetting.getChipCurrentBet() + denomination > maxVal);
      chipBtn.setOnAction(e -> {
        if (chipBetting.getChipCurrentBet() + denomination > maxVal
            || !chipBetting.hasAvailableChip(denomination)) {
          return;
        }
        chipBetting.addPendingChip(denomination);
        refreshAll.run();
        if (!pendingChipsPane.getChildren().isEmpty()) {
          ChipBetAnimations.animatePlacedChip(
              (Label) pendingChipsPane.getChildren().get(
                  pendingChipsPane.getChildren().size() - 1));
          ChipBetAnimations.animateBetAmountPulse(betAmountLabel);
        }
        updateChipTrayButtons(chipTray, maxVal);
      });
      chipTray.getChildren().add(chipBtn);
    }

    Button undoBtn = new Button(uiText.getString("action.undoChip"));
    undoBtn.getStyleClass().addAll("action-btn", "btn-undo-chip");
    undoBtn.setDisable(chipBetting.isPendingSelectionEmpty());
    undoBtn.setOnAction(e -> {
      if (!chipBetting.isPendingSelectionEmpty()) {
        chipBetting.undoLastPending();
        refreshAll.run();
        updateChipTrayButtons(chipTray, maxVal);
        undoBtn.setDisable(chipBetting.isPendingSelectionEmpty());
      }
    });

    Button clearBtn = new Button(uiText.getString("action.clearBet"));
    clearBtn.getStyleClass().addAll("action-btn", "btn-clear-bet");
    clearBtn.setDisable(chipBetting.isPendingSelectionEmpty());
    clearBtn.setOnAction(e -> {
      chipBetting.clearPendingChipSelection();
      refreshAll.run();
      updateChipTrayButtons(chipTray, maxVal);
      undoBtn.setDisable(true);
      clearBtn.setDisable(true);
    });

    Button exchangeBtn = new Button(uiText.getString("action.exchangeChips"));
    exchangeBtn.getStyleClass().addAll("action-btn", "btn-exchange-chips");
    exchangeBtn.setDisable(!chipBetting.isPendingSelectionEmpty());
    exchangeBtn.setOnAction(e -> {
      ChipExchangeDialog.show(primaryStage, chipBetting, uiText);
      refreshAll.run();
      updateChipTrayButtons(chipTray, maxVal);
    });

    Button submitBtn = new Button(formatActionLabel(actionName));
    submitBtn.getStyleClass().addAll("action-btn", "btn-place-bet");
    submitBtn.setOnAction(e -> {
      if (chipBetting.getChipCurrentBet() < minVal || chipBetting.getChipCurrentBet() > maxVal) {
        ChipBetAnimations.triggerBetErrorAnimation(betAmountLabel);
        return;
      }
      int betAmount = chipBetting.commitPendingToFeltAndClear();
      engine.handleAction(actionName, Map.of(inputName, betAmount));
    });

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

  private FlowPane createChipFlowPane() {
    FlowPane pane = new FlowPane(CHIP_FLOW_HGAP, CHIP_FLOW_VGAP);
    pane.getStyleClass().add("placed-chip-area");
    pane.setAlignment(Pos.CENTER_LEFT);
    pane.setPrefWrapLength(CHIP_FLOW_WRAP);
    return pane;
  }

  private void updateChipTrayButtons(HBox chipTray, int maxVal) {
    int idx = 0;
    for (int denomination : ChipBettingModel.DEFAULT_CHIP_DENOMINATIONS) {
      if (idx >= chipTray.getChildren().size()) {
        break;
      }
      Button btn = (Button) chipTray.getChildren().get(idx);
      int remaining = chipBetting.remainingInTray(denomination);
      btn.setText(denomination + "\nx" + remaining);
      btn.setDisable(remaining <= 0 || chipBetting.getChipCurrentBet() + denomination > maxVal);
      idx++;
    }
  }

  private void renderPendingChips(FlowPane pane) {
    pane.getChildren().clear();
    List<Integer> history = chipBetting.selectedChipHistory();
    int startIndex = Math.max(0, history.size() - ChipBettingModel.MAX_VISIBLE_CHIPS);
    for (int i = startIndex; i < history.size(); i++) {
      Label chip = createPlacedChip(history.get(i));
      pane.getChildren().add(chip);
    }
  }

  private void renderFeltChips(FlowPane pane) {
    pane.getChildren().clear();
    int rendered = 0;
    for (int denomination : ChipBettingModel.DEFAULT_CHIP_DENOMINATIONS) {
      int count = chipBetting.getFeltCount(denomination);
      for (int i = 0; i < count && rendered < ChipBettingModel.MAX_VISIBLE_CHIPS; i++) {
        pane.getChildren().add(createPlacedChip(denomination));
        rendered++;
      }
    }
  }

  private Label createPlacedChip(int denomination) {
    Label chip = new Label(String.valueOf(denomination));
    chip.getStyleClass().add("placed-chip");
    chip.setStyle(ChipBettingModel.chipStyleForValue(denomination));
    return chip;
  }

  @SuppressWarnings("unchecked")
  private void handleActionWithDialogs(
      AuthoredGameEngine engine, String actionName, List<Map<String, Object>> inputs) {
    Map<String, Object> data = new HashMap<>();
    String title = formatActionLabel(actionName);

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
        List<String> displayNames = new ArrayList<>(cardChoices.keySet());
        Optional<String> result = promptStringChoice(title, label, displayNames);
        if (result.isEmpty()) {
          return;
        }
        data.put(name, cardChoices.get(result.get()));
      } else {
        List<String> choices = resolveInputChoices(engine, type);
        if (choices.isEmpty()) {
          continue;
        }
        Optional<String> result = promptStringChoice(title, label, choices);
        if (result.isEmpty()) {
          return;
        }
        data.put(name, result.get());
      }
    }

    engine.handleAction(actionName, data);
  }

  private Optional<String> promptStringChoice(String title, String header, List<String> choices) {
    ChoiceDialog<String> dialog = new ChoiceDialog<>(choices.getFirst(), choices);
    dialog.setTitle(title);
    dialog.setHeaderText(header);
    dialog.setContentText("Choose:");
    styleDialog(dialog);
    return dialog.showAndWait();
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
    Map<String, String> choices = new LinkedHashMap<>();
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
