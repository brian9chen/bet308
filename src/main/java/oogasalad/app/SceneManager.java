package oogasalad.app;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.animation.PauseTransition;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.util.Duration;
import oogasalad.controller.ActionHandler;
import oogasalad.controller.GameController;
import oogasalad.model.config.ActionPanelConfigs;
import oogasalad.model.config.ActionPanelConfig;
import oogasalad.model.engine.GameEngine;
import oogasalad.model.player.BankrollTracker;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.blackjack.BlackjackRules;
import oogasalad.model.rules.poker.PokerRules;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GameTable;
import oogasalad.model.table.RulesTableState;
import oogasalad.view.board.BlackJackTableView;
import oogasalad.view.board.CardGameTableView;
import oogasalad.view.board.GameView;
import oogasalad.view.board.PokerTableView;
import oogasalad.view.controls.ActionPanel;

/**
 * Owns the Stage and coordinates scene transitions: Welcome → Game Select → Game.
 * Game launchers are registered via {@link #registerGameLauncher}, so adding a new
 * game type requires no modifications to this class.
 *
 * @author Allen Yao
 * @author Brian Chen
 * @author Michael Setji
 */
public class SceneManager {

  private static final Logger LOG = Logger.getLogger(SceneManager.class.getName());
  private static final double SCENE_WIDTH = 960;
  private static final double SCENE_HEIGHT = 640;
  private static final double CARD_WIDTH = 64;
  private static final String DEFAULT_UI_BUNDLE = "i18n.English";
  private static final int DEFAULT_BET_DIVISOR = 10;
  private static final double AI_THINK_DELAY_MS = 1000;

  private final Stage primaryStage;
  private final Map<String, Runnable> gameLaunchers = new HashMap<>();
  private ResourceBundle uiText;
  private boolean aiActionPending;

  /**
   * Creates a scene manager for the app's primary stage and registers all built-in
   * game launchers.
   *
   * @param primaryStage stage used to display all scenes
   */
  public SceneManager(Stage primaryStage) {
    this.primaryStage = Objects.requireNonNull(primaryStage, "primaryStage");
    this.uiText = ResourceBundle.getBundle(DEFAULT_UI_BUNDLE);
    registerBuiltInGames();
  }

  /**
   * Registers a game launcher for the given game type. When a tile with a matching
   * {@code gameType} is clicked, the provided launcher runs to build and show
   * the game scene.
   *
   * @param gameType identifier matching the {@code "gameType"} field in the game's JSON config
   * @param launcher runnable that sets up and displays the game scene
   */
  public void registerGameLauncher(String gameType, Runnable launcher) {
    gameLaunchers.put(
        Objects.requireNonNull(gameType, "gameType"),
        Objects.requireNonNull(launcher, "launcher")
    );
  }

  /**
   * Shows the welcome scene as the app's first screen. The Continue button advances
   * to the game selection screen.
   */
  public void showSplash() {
    Runnable onContinue = this::showGameSelect;
    Consumer<String> onLanguageChanged = this::setLanguageBundle;
    SplashScreen splash = new SplashScreen(uiText);
    Scene splashScene = splash.buildScene(
        onContinue, onLanguageChanged, SCENE_WIDTH, SCENE_HEIGHT
    );
    applySharedStyling(splashScene);
    primaryStage.setTitle(uiText.getString("window.title.app"));
    primaryStage.setScene(splashScene);
    primaryStage.show();
  }

  /**
   * Shows the game selection grid. Clicking a tile launches the corresponding game;
   * clicking Back returns to the welcome screen.
   */
  public void showGameSelect() {
    GameSelectController controller = new GameSelectController();
    List<GameSelectController.GameInfo> games = controller.loadAvailableGames(uiText);

    GameSelectView selectView = new GameSelectView(uiText, games);
    Scene selectScene = selectView.buildScene(
        this::showGame, this::showSplash, SCENE_WIDTH, SCENE_HEIGHT
    );
    applySharedStyling(selectScene);
    primaryStage.setTitle(uiText.getString("window.title.app"));
    primaryStage.setScene(selectScene);
  }

  /**
   * Dispatches to the registered game launcher for the given type. If no launcher
   * is registered, logs a warning and returns to the game selection screen.
   *
   * @param gameType identifier from the JSON config (e.g. "blackjack", "poker")
   */
  public void showGame(String gameType) {
    Runnable launcher = gameLaunchers.get(gameType);
    if (launcher == null) {
      LOG.log(Level.WARNING, "No launcher registered for game type: {0}", gameType);
      showGameSelect();
      return;
    }
    launcher.run();
  }


  private void launchBlackjack() {
    String playerName = uiText.getString("player.you");
    int startingBalance = BankrollTracker.getInstance().getBankroll();
    GameEngine gameEngine = new GameEngine(List.of(playerName), startingBalance, new Random());
    GameController gameController = new GameController(gameEngine, gameEngine);
    GameRules rules = gameEngine.rules();

    RulesTableState table = requireRulesTableState(gameController.latestState());
    ActionPanelConfig blackjackPanelConfig =
        withStartingStackBetScale(ActionPanelConfigs.forBlackjack(uiText), table.balance(playerName));
    BlackJackTableView tableView =
        new BlackJackTableView(
            table, CARD_WIDTH, uiText, (BlackjackRules) rules, blackjackPanelConfig.chipDenominations());
    tableView.refresh(table);

    ActionPanel panel = new ActionPanel(blackjackPanelConfig, uiText);
    ActionHandler actionHandler = new ActionHandler(panel, gameController, playerName);
    GamePhase[] previousPhase = new GamePhase[] {null};
    gameController.addStateObserver(state -> {
        refreshViewsFromState(state, rules, tableView, panel, playerName, previousPhase);
        syncBankroll(state, playerName);
    });
    refreshViewsFromState(table, rules, tableView, panel, playerName, previousPhase);

    showGameScene(tableView, panel, actionHandler, "window.title.blackjack");
  }


  private void launchPoker() {
    showPokerModeSelect();
  }

  private void showPokerModeSelect() {
    PokerModeSelectView modeView = new PokerModeSelectView(uiText);
    Scene scene = modeView.buildScene(this::showPokerConfig, this::showGameSelect,
        SCENE_WIDTH, SCENE_HEIGHT);
    applySharedStyling(scene);
    primaryStage.setTitle(uiText.getString("window.title.poker"));
    primaryStage.setScene(scene);
  }

  private void showPokerConfig() {
    PokerConfigView configView = new PokerConfigView(uiText, BankrollTracker.getInstance());
    Scene scene = configView.buildScene(this::launchPokerGame, this::showPokerModeSelect,
        SCENE_WIDTH, SCENE_HEIGHT);
    applySharedStyling(scene);
    primaryStage.setTitle(uiText.getString("window.title.poker"));
    primaryStage.setScene(scene);
  }

  private void launchPokerGame(PokerGameConfig config) {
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

    ActionPanelConfig pokerPanelConfig = ActionPanelConfigs.forPoker(uiText);
    PokerTableView tableView = new PokerTableView(
        table, CARD_WIDTH, uiText, playerName);
    tableView.refresh(table);

    ActionPanel panel = new ActionPanel(pokerPanelConfig, uiText);
    panel.setOnExitAction(() -> {
      int currentStack = table.balance(playerName);
      BankrollTracker.getInstance().deposit(currentStack);
      showGameSelect();
    });
    ActionHandler actionHandler = new ActionHandler(panel, gameController, playerName);
    GamePhase[] previousPhase = new GamePhase[] {null};
    gameController.addStateObserver(state -> {
      refreshViewsFromState(state, rules, tableView, panel, playerName, previousPhase);
      scheduleAiActionIfNeeded(state, rules, gameController, playerName);
    });
    refreshViewsFromState(table, rules, tableView, panel, playerName, previousPhase);
    scheduleAiActionIfNeeded(table, rules, gameController, playerName);

    showGameScene(tableView, panel, actionHandler, "window.title.poker");
  }

  private void registerBuiltInGames() {
    registerGameLauncher("blackjack", this::launchBlackjack);
    registerGameLauncher("poker", this::launchPoker);
  }

  private void showGameScene(
      Node tableViewNode, ActionPanel panel, ActionHandler actionHandler, String titleKey) {
    GameView root = new GameView(tableViewNode, panel);
    Scene gameScene = new Scene(root, SCENE_WIDTH, SCENE_HEIGHT);
    applySharedStyling(gameScene);

    String title = uiText.containsKey(titleKey) ? uiText.getString(titleKey) : titleKey;
    primaryStage.setTitle(title);
    primaryStage.setScene(gameScene);
    root.setUserData(actionHandler);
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

  private void scheduleAiActionIfNeeded(
      GameTable state, GameRules rules, GameController controller, String humanPlayerId) {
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
    if (!isBettingRelevantPhase(table.phase())) {
      return;
    }
    List<ActionType> actions = rules.availableActions(activePlayer, table);
    if (actions.isEmpty()) {
      return;
    }
    GameAction aiAction;
    if (actions.contains(ActionType.FOLD)) {
      aiAction = GameAction.of(ActionType.FOLD, activePlayer);
    } else {
      aiAction = GameAction.of(actions.get(0), activePlayer);
    }
    aiActionPending = true;
    PauseTransition pause = new PauseTransition(Duration.millis(AI_THINK_DELAY_MS));
    pause.setOnFinished(e -> {
      aiActionPending = false;
      controller.handleAction(aiAction);
    });
    pause.play();
  }

  private static boolean isBettingRelevantPhase(GamePhase phase) {
    return phase == GamePhase.BETTING
        || phase == GamePhase.PRE_FLOP
        || phase == GamePhase.FLOP
        || phase == GamePhase.TURN
        || phase == GamePhase.RIVER;
  }

  private static void syncBankroll(GameTable state, String playerName) {
    if (state instanceof RulesTableState table) {
      BankrollTracker.getInstance().setBankroll(table.balance(playerName));
    }
  }

  private static RulesTableState requireRulesTableState(GameTable state) {
    if (state instanceof RulesTableState rulesTableState) {
      return rulesTableState;
    }
    throw new IllegalStateException("Expected RulesTableState from engine state");
  }

  private static ActionPanelConfig withStartingStackBetScale(ActionPanelConfig config, int startingStack) {
    int safeStartingStack = Math.max(startingStack, 1);
    int minBet = Math.max(1, Math.min(config.minBet(), safeStartingStack));
    int maxBet = Math.max(minBet, safeStartingStack);
    int suggestedDefaultBet = Math.max(minBet, safeStartingStack / DEFAULT_BET_DIVISOR);
    int defaultBet = Math.max(minBet, Math.min(maxBet, Math.max(config.defaultBet(), suggestedDefaultBet)));
    return new ActionPanelConfig(
        config.buttons(),
        config.showBetControls(),
        minBet,
        maxBet,
        defaultBet,
        config.chipDenominations()
    );
  }


  private void refreshViewsFromState(
      GameTable state,
      GameRules rules,
      CardGameTableView tableView,
      ActionPanel panel,
      String playerId,
      GamePhase[] previousPhaseHolder
  ) {
    RulesTableState table = requireRulesTableState(state);
    GamePhase phase = table.phase();

    boolean newRoundStarted =
        (phase == GamePhase.BETTING && previousPhaseHolder[0] != GamePhase.BETTING)
        || (phase == GamePhase.PRE_FLOP && previousPhaseHolder[0] != GamePhase.PRE_FLOP);
    if (newRoundStarted) {
      panel.resetForNewRound();
    }

    boolean isPlayerTurn = playerId.equals(table.activePlayerId());
    boolean showBets = isPlayerTurn && isBettingRelevantPhase(phase);
    panel.showBetControls(showBets);
    panel.updateChipState(table.balance(playerId), table.bet(playerId));
    panel.updateAvailableActions(rules.availableActions(playerId, table));

    tableView.refresh(table);
    previousPhaseHolder[0] = phase;
  }
}
