package oogasalad.app.poker;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.ResourceBundle;
import javafx.animation.PauseTransition;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.util.Duration;
import oogasalad.controller.ActionHandler;
import oogasalad.controller.GameController;
import oogasalad.model.ai.AIDecisionEngine;
import oogasalad.model.ai.AlwaysCallEngine;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;
import oogasalad.model.ai.poker.PokerGameContext;
import oogasalad.model.config.ActionPanelConfig;
import oogasalad.model.config.ActionPanelConfigs;
import oogasalad.model.engine.GameEvent;
import oogasalad.model.engine.GameEngine;
import oogasalad.model.player.BankrollTracker;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.poker.PokerRules;
import oogasalad.model.table.RulesTableState;
import oogasalad.view.board.CardGameTableView;
import oogasalad.view.board.GameView;
import oogasalad.view.board.PokerTableView;
import oogasalad.view.controls.ActionPanel;

/**
 * Encapsulates the full poker launch flow: mode select -> config -> game session, plus
 * AI action scheduling. Keeps poker-specific wiring out of SceneManager.
 *
 * @author Brian Chen
 */
public class PokerGameLauncher {

  private static final double AI_THINK_DELAY_MS = 1000;
  private static final double CARD_WIDTH = 64;

  private final Stage primaryStage;
  private final ResourceBundle uiText;
  private final double sceneWidth;
  private final double sceneHeight;
  private final Runnable onNavigateBack;
  private final SceneStyling sceneStyling;

  private boolean aiActionPending;
  private HandActionLog handActionLog;
  private AIDecisionEngine aiEngine;

  /**
   * Callback for applying shared CSS to a scene (avoids coupling to SceneManager internals).
   */
  @FunctionalInterface
  public interface SceneStyling {
    void apply(Scene scene);
  }

  /**
   * @param primaryStage   the app stage
   * @param uiText         localized text bundle
   * @param sceneWidth     standard scene width
   * @param sceneHeight    standard scene height
   * @param onNavigateBack called when the player wants to go back to game select
   * @param sceneStyling   callback to apply shared CSS to a scene
   */
  public PokerGameLauncher(
      Stage primaryStage,
      ResourceBundle uiText,
      double sceneWidth,
      double sceneHeight,
      Runnable onNavigateBack,
      SceneStyling sceneStyling) {
    this.primaryStage = Objects.requireNonNull(primaryStage, "primaryStage");
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    this.sceneWidth = sceneWidth;
    this.sceneHeight = sceneHeight;
    this.onNavigateBack = Objects.requireNonNull(onNavigateBack, "onNavigateBack");
    this.sceneStyling = Objects.requireNonNull(sceneStyling, "sceneStyling");
  }

  /**
   * Entry point: shows the mode selection screen.
   */
  public void launch() {
    showModeSelect();
  }

  private void showModeSelect() {
    PokerModeSelectView modeView = new PokerModeSelectView(uiText);
    Scene scene = modeView.buildScene(this::showConfig, onNavigateBack, sceneWidth, sceneHeight);
    sceneStyling.apply(scene);
    primaryStage.setTitle(uiText.getString("window.title.poker"));
    primaryStage.setScene(scene);
  }

  private void showConfig() {
    PokerConfigView configView = new PokerConfigView(uiText, BankrollTracker.getInstance());
    Scene scene = configView.buildScene(this::launchGame, this::showModeSelect,
        sceneWidth, sceneHeight);
    sceneStyling.apply(scene);
    primaryStage.setTitle(uiText.getString("window.title.poker"));
    primaryStage.setScene(scene);
  }

  private void launchGame(PokerGameConfig config) {
    String playerName = uiText.getString("player.you");
    BankrollTracker.getInstance().deduct(config.startingStack());

    List<String> seatOrder = new ArrayList<>();
    seatOrder.add(playerName);
    for (int i = 1; i <= config.aiCount(); i++) {
      seatOrder.add("AI " + i);
    }

    PokerRules pokerRules = new PokerRules(
        "texas_holdem", config.smallBlind(), config.bigBlind(), 2, 5);
    RulesTableState table = new RulesTableState(seatOrder, config.startingStack());
    GameEngine gameEngine = new GameEngine(pokerRules, table, new Random());
    gameEngine.setupTable();
    GameController gameController = new GameController(gameEngine, gameEngine);
    GameRules rules = gameEngine.rules();

    handActionLog = new HandActionLog();
    aiEngine = new AlwaysCallEngine();

    // TODO: uncomment this when we have an LLM API key
    // aiEngine = new LLMDecisionEngine(new PokerPromptBuilder(), new OpenAIClient("sk-your-key"));

    gameController.addEventObserver(event -> {
      if (event.type() == GameEvent.Type.ACTION_APPLIED
          && event.actionType().isPresent()
          && event.playerId().isPresent()) {
        handActionLog.record(
            event.playerId().get(), event.actionType().get(), table.phase().name());
      }
    });

    ActionPanelConfig pokerPanelConfig = ActionPanelConfigs.forPoker(uiText);
    PokerTableView tableView = new PokerTableView(table, CARD_WIDTH, uiText, playerName);
    tableView.refresh(table);

    ActionPanel panel = new ActionPanel(pokerPanelConfig, uiText);
    panel.setOnExitAction(() -> {
      int currentStack = table.balance(playerName);
      BankrollTracker.getInstance().deposit(currentStack);
      onNavigateBack.run();
    });
    ActionHandler actionHandler = new ActionHandler(panel, gameController, playerName);

    GamePhase[] previousPhase = new GamePhase[] {null};
    gameController.addStateObserver(state -> {
      refreshViewsFromState(state, rules, tableView, panel, playerName, previousPhase);
      scheduleAiActionIfNeeded(state, pokerRules, gameController, playerName);
    });
    refreshViewsFromState(table, rules, tableView, panel, playerName, previousPhase);
    scheduleAiActionIfNeeded(table, pokerRules, gameController, playerName);

    showGameScene(tableView, panel, actionHandler);
  }

  private void showGameScene(Node tableViewNode, ActionPanel panel, ActionHandler actionHandler) {
    GameView root = new GameView(tableViewNode, panel);
    Scene gameScene = new Scene(root, sceneWidth, sceneHeight);
    sceneStyling.apply(gameScene);
    primaryStage.setTitle(uiText.getString("window.title.poker"));
    primaryStage.setScene(gameScene);
    root.setUserData(actionHandler);
  }

  // =========================================================================
  // AI scheduling
  // =========================================================================

  private void scheduleAiActionIfNeeded(
      GameTable state, PokerRules pokerRules, GameController controller, String humanPlayerId) {
    if (aiActionPending) {
      return;
    }
    if (!(state instanceof RulesTableState table)) {
      return;
    }
    String activePlayer = table.activePlayerId();
    if (activePlayer.equals(humanPlayerId)) {
      return;
    }
    if (!isPokerActionPhase(table.phase())) {
      if (table.phase() == GamePhase.ROUND_COMPLETE) {
        handActionLog.clear();
      }
      return;
    }
    List<ActionType> actions = pokerRules.availableActions(activePlayer, table);
    if (actions.isEmpty()) {
      return;
    }

    GameContext context = PokerGameContext.fromTableState(table, pokerRules, activePlayer);
    GameAction aiAction = aiEngine.decideAction(context, handActionLog, actions);

    aiActionPending = true;
    PauseTransition pause = new PauseTransition(Duration.millis(AI_THINK_DELAY_MS));
    pause.setOnFinished(e -> {
      aiActionPending = false;
      controller.handleAction(aiAction);
    });
    pause.play();
  }

  private static boolean isPokerActionPhase(GamePhase phase) {
    return phase == GamePhase.PRE_FLOP
        || phase == GamePhase.FLOP
        || phase == GamePhase.TURN
        || phase == GamePhase.RIVER;
  }

  // =========================================================================
  // View refresh
  // =========================================================================

  private static void refreshViewsFromState(
      GameTable state,
      GameRules rules,
      CardGameTableView tableView,
      ActionPanel panel,
      String playerId,
      GamePhase[] previousPhaseHolder) {
    if (!(state instanceof RulesTableState table)) {
      throw new IllegalStateException("Expected RulesTableState");
    }
    GamePhase phase = table.phase();

    if (phase == GamePhase.PRE_FLOP && previousPhaseHolder[0] != GamePhase.PRE_FLOP) {
      panel.resetForNewRound();
    }

    boolean isPlayerTurn = playerId.equals(table.activePlayerId());
    boolean showBets = isPlayerTurn && isPokerActionPhase(phase);
    panel.showBetControls(showBets);
    panel.updateChipState(table.balance(playerId), table.bet(playerId));
    panel.updateAvailableActions(rules.availableActions(playerId, table));

    tableView.refresh(table);
    previousPhaseHolder[0] = phase;
  }
}
