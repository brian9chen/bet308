package oogasalad.app;

import java.util.List;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.function.Consumer;
import javafx.scene.Scene;
import javafx.stage.Stage;
import oogasalad.controller.ActionHandler;
import oogasalad.controller.GameController;
import oogasalad.model.config.ActionPanelConfigs;
import oogasalad.model.engine.GameEngine;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.GameTable;
import oogasalad.model.table.RulesTableState;
import oogasalad.view.board.BlackJackTableView;
import oogasalad.view.board.GameView;
import oogasalad.view.controls.ActionPanel;

/**
 * Owns the Stage; swaps scenes (splash → menu → game → menu).
 *
 * @author Allen Yao
 */
public class SceneManager {

  private static final double SCENE_WIDTH = 960;
  private static final double SCENE_HEIGHT = 640;
  private static final double CARD_WIDTH = 64;
  private static final String DEFAULT_UI_BUNDLE = "i18n.English";

  private final Stage primaryStage;
  private ResourceBundle uiText;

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
   * Shows the splash scene as the app's first screen.
   */
  public void showSplash() {
    Consumer<String> onLanguageChanged = this::setLanguageBundle;
    SplashScreen splash = new SplashScreen(uiText);
    Scene splashScene = splash.buildScene(
        this::showBlackjack, onLanguageChanged, SCENE_WIDTH, SCENE_HEIGHT
    );
    applySharedStyling(splashScene);
    primaryStage.setTitle(uiText.getString("window.title.app"));
    primaryStage.setScene(splashScene);
    primaryStage.show();
  }

  /**
   * Shows the blackjack scene and wires engine-controller-view integration.
   */
  public void showBlackjack() {
    String playerName = uiText.getString("player.you");
    GameEngine gameEngine = new GameEngine(List.of(playerName));
    GameController gameController = new GameController(gameEngine, gameEngine);

    RulesTableState table = requireRulesTableState(gameController.latestState());
    BlackJackTableView tableView = new BlackJackTableView(table, CARD_WIDTH, uiText);
    tableView.refreshBlackjack(table, true);

    ActionPanel panel = new ActionPanel(ActionPanelConfigs.forBlackjack(uiText), uiText);
    ActionHandler actionHandler = new ActionHandler(panel, gameController, playerName);
    GamePhase[] previousPhase = new GamePhase[] {null};
    gameController.addStateObserver(state ->
        refreshViewsFromState(state, tableView, panel, playerName, previousPhase)
    );
    refreshViewsFromState(table, tableView, panel, playerName, previousPhase);

    GameView root = new GameView(tableView, panel);
    Scene gameScene = new Scene(root, SCENE_WIDTH, SCENE_HEIGHT);
    applySharedStyling(gameScene);

    primaryStage.setTitle(uiText.getString("window.title.blackjack"));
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

  private static RulesTableState requireRulesTableState(GameTable state) {
    if (state instanceof RulesTableState rulesTableState) {
      return rulesTableState;
    }
    throw new IllegalStateException("Expected RulesTableState from engine state");
  }

  private void refreshViewsFromState(
      GameTable state,
      BlackJackTableView tableView,
      ActionPanel panel,
      String playerId,
      GamePhase[] previousPhaseHolder
  ) {
    RulesTableState table = requireRulesTableState(state);
    GamePhase phase = table.phase();

    if (phase == GamePhase.BETTING && previousPhaseHolder[0] != GamePhase.BETTING) {
      panel.resetForNewRound();
    }

    panel.showBetControls(phase == GamePhase.BETTING && playerId.equals(table.activePlayerId()));
    panel.updateAvailableActions(availableActionsFor(table, playerId));

    boolean hideDealerHoleCard = phase != GamePhase.DEALER
        && phase != GamePhase.RESOLUTION
        && phase != GamePhase.ROUND_COMPLETE;
    tableView.refreshBlackjack(table, hideDealerHoleCard);
    previousPhaseHolder[0] = phase;
  }

  private List<ActionType> availableActionsFor(RulesTableState table, String playerId) {
    if (!playerId.equals(table.activePlayerId())) {
      return List.of();
    }
    if (table.phase() != GamePhase.PLAYING) {
      return List.of();
    }
    boolean canDoubleDown = table.playerHand(playerId).size() == 2 && table.bet(playerId) > 0;
    if (canDoubleDown) {
      return List.of(ActionType.HIT, ActionType.STAND, ActionType.DOUBLE_DOWN);
    }
    return List.of(ActionType.HIT, ActionType.STAND);
  }
}
