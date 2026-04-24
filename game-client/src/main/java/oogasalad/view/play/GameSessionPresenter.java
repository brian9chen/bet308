package oogasalad.view.play;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.concurrent.ExecutorService;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import oogasalad.model.betting.ChipBettingState;
import oogasalad.model.ai.AIDecisionResult;
import oogasalad.model.ai.AIPlayerHandler;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.model.engine.GameplaySession;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import oogasalad.net.RemoteGameplaySession;
import oogasalad.view.betting.ChipBettingPanel;
import oogasalad.view.board.AuthoredTableView;
import oogasalad.view.board.GameStateRefreshable;
import oogasalad.view.board.GameView;
import oogasalad.view.board.PokerTableView;
import oogasalad.view.board.TableRoundEndPopup;

/**
 * Owns all UI for an active game session: builds the game scene, manages the dynamic action rail,
 * chip betting, AI advice, action-input dialogs, round-end overlay, and engine timing configuration.
 *
 * <p>Receives a {@link GameplaySession} (local or remote) and callbacks from the application
 * layer; never navigates or touches auth state directly.
 *
 * @author Allen Yao
 */
public final class GameSessionPresenter {

  private static final double CARD_WIDTH = 72;

  private final GameplaySession session;
  private final String playerHint;
  private final String definitionPathHint;
  private final ChipBettingState chipBetting;
  private final ResourceBundle uiText;
  private final Stage primaryStage;
  private final ExecutorService aiExecutor;
  private final Runnable onExitRequested;
  private final GameActionInputCollector actionInputCollector;
  private final LlmAdviceCoordinator llmAdviceCoordinator;
  private String roundEndOverlayKey;
  private GameView gameView;

  /**
   * @param session            the active local or remote gameplay session
   * @param playerHint         local player seat id (local games) or display name (network games
   *                           until JOINED arrives)
   * @param definitionPathHint used to select the correct table layout (poker vs generic); may be
   *                           an empty string for network games
   * @param chipBetting        shared chip-tray state for the session; caller must reset it before
   *                           construction
   * @param uiText             localised strings
   * @param primaryStage       owner stage; used only for dialog parenting and CSS mirroring
   * @param aiExecutor         single-thread executor for off-FX AI/LLM work
   * @param onExitRequested    called when the player clicks Back or the engine fires an "exit"
   *                           action; the app layer is responsible for session teardown and
   *                           navigation
   */
  public GameSessionPresenter(
      GameplaySession session,
      String playerHint,
      String definitionPathHint,
      ChipBettingState chipBetting,
      ResourceBundle uiText,
      Stage primaryStage,
      ExecutorService aiExecutor,
      Runnable onExitRequested) {
    this.session = Objects.requireNonNull(session, "session");
    this.playerHint = Objects.requireNonNull(playerHint, "playerHint");
    this.definitionPathHint = definitionPathHint != null ? definitionPathHint : "";
    this.chipBetting = Objects.requireNonNull(chipBetting, "chipBetting");
    this.uiText = Objects.requireNonNull(uiText, "uiText");
    this.primaryStage = Objects.requireNonNull(primaryStage, "primaryStage");
    this.aiExecutor = Objects.requireNonNull(aiExecutor, "aiExecutor");
    this.onExitRequested = Objects.requireNonNull(onExitRequested, "onExitRequested");
    this.actionInputCollector = new GameActionInputCollector(session, uiText, primaryStage);
    this.llmAdviceCoordinator = new LlmAdviceCoordinator(uiText, primaryStage, aiExecutor);
  }

  // ---------------------------------------------------------------------------
  // Public scene builders
  // ---------------------------------------------------------------------------

  /**
   * Builds the game scene for a local (single-player / AI) session. Also registers the state
   * listener on the session — call this once per session.
   */
  public Scene buildScene(double width, double height) {
    Pane tableView = createTableView(definitionPathHint);
    VBox actionPanel = createActionPanel();
    gameView = new GameView(tableView, actionPanel, createBackButton(), uiText);
    attachStateListener(tableView, actionPanel);
    return styledScene(gameView, width, height);
  }

  /**
   * Builds the game scene for a networked session, wrapping it with a lobby status bar. Also
   * registers the session's state listener — call this once per session.
   */
  public Scene buildNetworkScene(
      String roomId, RemoteGameplaySession remoteSession, double width, double height) {
    StackPane tableHolder = buildNetworkTableHolder();
    VBox actionPanel = createActionPanel();
    gameView = new GameView(tableHolder, actionPanel, createBackButton(), uiText);

    BorderPane shell = new BorderPane();
    shell.setTop(buildLobbyBar(roomId, remoteSession));
    shell.setCenter(gameView);

    attachStateListener(tableHolder, actionPanel);
    return styledScene(shell, width, height);
  }

  /**
   * Injects JavaFX-based timing schedulers into an {@link AuthoredGameEngine}. Call this once per
   * engine, before {@code engine.start()}.
   */
  public void configureEngine(AuthoredGameEngine engine) {
    engine.setPhaseTransitionScheduler(
        (phaseName, startPhase) -> scheduleDelayed(phaseDelayMs(phaseName), startPhase));
    engine.setActionDelayScheduler(
        continuation -> scheduleDelayed(220, continuation));
    engine.setAiDecisionExecutor(
        (decide, apply) -> aiExecutor.execute(() -> {
          AIDecisionResult result = decide.get();
          Platform.runLater(() -> apply.accept(result));
        }));
  }

  // ---------------------------------------------------------------------------
  // Scene construction helpers
  // ---------------------------------------------------------------------------

  private static Scene styledScene(Parent root, double width, double height) {
    Scene scene = new Scene(root, width, height);
    var css = GameSessionPresenter.class.getResource("/css/game.css");
    if (css != null) {
      scene.getStylesheets().add(css.toExternalForm());
    }
    return scene;
  }

  private static VBox createActionPanel() {
    VBox panel = new VBox(12);
    panel.setAlignment(Pos.TOP_CENTER);
    panel.setFillWidth(true);
    panel.setPadding(new Insets(14, 12, 14, 12));
    panel.getStyleClass().add("action-panel");
    return panel;
  }

  private Button createBackButton() {
    Button btn = new Button(uiText.getString("game.backButton"));
    btn.getStyleClass().addAll("action-btn", "btn-active");
    btn.setOnAction(e -> onExitRequested.run());
    return btn;
  }

  private Pane createTableView(String pathHint) {
    if (isPokerLayout(pathHint)) {
      return new PokerTableView(session.gameState(), CARD_WIDTH, uiText, playerHint);
    }
    return new AuthoredTableView(session.gameState(), CARD_WIDTH, playerHint);
  }

  private static boolean isPokerLayout(String path) {
    if (path == null || path.isBlank()) {
      return false;
    }
    String name = java.nio.file.Path.of(path).getFileName().toString().toLowerCase(Locale.ROOT);
    return name.endsWith(".json") && name.startsWith("poker");
  }

  private StackPane buildNetworkTableHolder() {
    StackPane holder = new StackPane();
    Label waitLabel = new Label(uiText.getString("multiplayer.waitingInLobby"));
    waitLabel.getStyleClass().add("splash-subtitle");
    holder.getChildren().add(waitLabel);
    return holder;
  }

  private HBox buildLobbyBar(String roomId, RemoteGameplaySession remoteSession) {
    Label statusLabel = new Label(uiText.getString("multiplayer.connecting"));
    statusLabel.getStyleClass().add("splash-subtitle");
    remoteSession.addLobbyListener(lobby -> statusLabel.setText(
        String.format(uiText.getString("multiplayer.lobbyStatus"),
            lobby.get("currentPlayers").getAsInt(),
            lobby.get("maxPlayers").getAsInt())));

    TextField roomIdField = new TextField(roomId);
    roomIdField.setEditable(false);
    roomIdField.setPrefWidth(280);

    HBox bar = new HBox(12,
        new Label(uiText.getString("multiplayer.roomIdLabel")),
        roomIdField,
        buildCopyRoomIdButton(roomId),
        statusLabel);
    bar.setAlignment(Pos.CENTER_LEFT);
    bar.setPadding(new Insets(8, 12, 8, 12));
    return bar;
  }

  private Button buildCopyRoomIdButton(String roomId) {
    Button btn = new Button(uiText.getString("multiplayer.copyRoomId"));
    btn.setOnAction(e -> {
      ClipboardContent content = new ClipboardContent();
      content.putString(roomId);
      Clipboard.getSystemClipboard().setContent(content);
    });
    return btn;
  }

  // ---------------------------------------------------------------------------
  // Engine timing configuration
  // ---------------------------------------------------------------------------

  private static long phaseDelayMs(String phaseName) {
    return switch (phaseName) {
      case "resolution" -> 350L;
      case "cleanup" -> 900L;
      default -> 0L;
    };
  }

  private static void scheduleDelayed(long delayMs, Runnable action) {
    if (delayMs <= 0) {
      action.run();
      return;
    }
    PauseTransition pause = new PauseTransition(Duration.millis(delayMs));
    pause.setOnFinished(e -> action.run());
    pause.play();
  }

  // ---------------------------------------------------------------------------
  // State listener
  // ---------------------------------------------------------------------------

  private void attachStateListener(Node tableRegion, VBox actionPanel) {
    session.addStateListener(gs -> {
      String seatId = resolveSeatId();
      if (seatId == null) {
        return;
      }
      PlayerState ps = gs.player(seatId);
      chipBetting.updateChipState(ps.balance(), ps.currentBet());
      updateTableForState(tableRegion, gs, seatId);
      syncRoundEndOverlay(gs, seatId);
      updateActionPanel(actionPanel, seatId);
    });
  }

  private String resolveSeatId() {
    return session instanceof RemoteGameplaySession r ? r.localPlayerId() : playerHint;
  }

  private void updateTableForState(Node tableRegion, GameState gs, String seatId) {
    if (tableRegion instanceof StackPane sp && session instanceof RemoteGameplaySession r) {
      populateNetworkTableHolder(sp, gs, seatId, r.gameType());
    } else {
      findRefreshable(tableRegion).ifPresent(v -> v.refresh(gs));
    }
  }

  /**
   * On the first state snapshot, replaces the waiting label with the actual table view.
   * On subsequent updates, refreshes the existing table in place.
   */
  private void populateNetworkTableHolder(
      StackPane holder, GameState gs, String seatId, String gameType) {
    boolean hasTable = holder.getChildren().stream()
        .anyMatch(n -> n instanceof GameStateRefreshable);
    if (hasTable) {
      findRefreshable(holder).ifPresent(v -> v.refresh(gs));
    } else {
      holder.getChildren().setAll(createNetworkTableView(gs, seatId, gameType));
    }
  }

  private Node createNetworkTableView(GameState gs, String seatId, String gameType) {
    return "poker".equals(gameType)
        ? new PokerTableView(gs, CARD_WIDTH, uiText, seatId)
        : new AuthoredTableView(gs, CARD_WIDTH, seatId);
  }

  /**
   * Finds the first {@link GameStateRefreshable} at or within the given node. New table-view types
   * just need to implement the interface — no code changes required here.
   */
  private static Optional<GameStateRefreshable> findRefreshable(Node node) {
    if (node instanceof GameStateRefreshable r) {
      return Optional.of(r);
    }
    if (node instanceof Pane pane) {
      return pane.getChildren().stream()
          .filter(n -> n instanceof GameStateRefreshable)
          .map(n -> (GameStateRefreshable) n)
          .findFirst();
    }
    return Optional.empty();
  }

  // ---------------------------------------------------------------------------
  // Round-end overlay
  // ---------------------------------------------------------------------------

  private void syncRoundEndOverlay(GameState gs, String playerName) {
    TableRoundEndPopup overlay = gameView.getTableRoundEndPopup();
    String result = gs.roundResults().get(playerName);

    if (result == null || !overlay.supportsResultToken(result)) {
      hideOverlayIfSettled(overlay);
      return;
    }
    String key = playerName + "|" + result;
    if (!key.equals(roundEndOverlayKey) || !overlay.isAwaitingUserDismiss()) {
      roundEndOverlayKey = key;
      overlay.showResult(result);
    }
  }

  private void hideOverlayIfSettled(TableRoundEndPopup overlay) {
    if (!overlay.isAwaitingUserDismiss()) {
      roundEndOverlayKey = null;
      overlay.hide();
    }
  }

  private void dismissRoundEndOverlay() {
    roundEndOverlayKey = null;
    if (gameView != null) {
      gameView.getTableRoundEndPopup().hide();
    }
  }

  // ---------------------------------------------------------------------------
  // Dynamic action panel
  // ---------------------------------------------------------------------------

  private void updateActionPanel(VBox actionPanel, String playerId) {
    actionPanel.getChildren().clear();

    if (!isActionInputReady()) {
      return;
    }

    String pending = session.pendingPlayerId();
    if (!playerId.equals(pending)) {
      showAiThinkingIfApplicable(actionPanel, pending);
      return;
    }

    List<String> actions = session.allowedActions();
    if (actions == null || actions.isEmpty()) {
      return;
    }

    Map<String, Object> inputsMeta = session.pendingActionInputs();
    ActionCategories categories = categorizeActions(actions, inputsMeta);

    addPlainButtonColumn(actionPanel, categories.plain(), inputsMeta, playerId);
    addChipPanels(actionPanel, categories.chip(), inputsMeta);
  }

  private boolean isActionInputReady() {
    if (session instanceof RemoteGameplaySession r && !r.hasRenderableState()) {
      return false;
    }
    return session.isAwaitingInput();
  }

  private void showAiThinkingIfApplicable(VBox actionPanel, String pendingId) {
    if (pendingId == null) {
      return;
    }
    PlayerState ps = session.gameState().players().get(pendingId);
    if (ps != null && AIPlayerHandler.isAIPlayer(ps.type())) {
      showAiThinking(actionPanel);
    }
  }

  /** Splits actions into those that need a chip-tray input vs those that use plain buttons. */
  private ActionCategories categorizeActions(
      List<String> actions, Map<String, Object> inputsMeta) {
    List<String> plain = new ArrayList<>();
    List<String> chip = new ArrayList<>();
    for (String action : actions) {
      List<Map<String, Object>> inputs = resolveInputsFor(inputsMeta, action);
      if (inputs != null && ChipBettingPanel.hasNumberInput(inputs)) {
        chip.add(action);
      } else {
        plain.add(action);
      }
    }
    return new ActionCategories(plain, chip);
  }

  private record ActionCategories(List<String> plain, List<String> chip) {}

  private void addPlainButtonColumn(
      VBox actionPanel,
      List<String> actions,
      Map<String, Object> inputsMeta,
      String playerId) {
    if (actions.isEmpty()) {
      return;
    }
    double colW = ChipBettingPanel.ACTION_COLUMN_WIDTH_PX;
    VBox column = buildFixedWidthVBox(colW, 8);

    for (String actionName : actions) {
      column.getChildren().add(
          buildActionButton(actionName, resolveInputsFor(inputsMeta, actionName), colW));
    }
    if (session instanceof AuthoredGameEngine engine) {
      column.getChildren().add(createAskAIButton(engine, playerId, colW));
    }
    actionPanel.getChildren().add(column);
  }

  private static VBox buildFixedWidthVBox(double width, double spacing) {
    VBox box = new VBox(spacing);
    box.setAlignment(Pos.TOP_CENTER);
    box.setFillWidth(true);
    box.setMinWidth(width);
    box.setPrefWidth(width);
    box.setMaxWidth(width);
    return box;
  }

  private Button buildActionButton(
      String actionName, List<Map<String, Object>> inputs, double colW) {
    Button btn = new Button(formatActionLabel(actionName));
    btn.getStyleClass().addAll("action-btn", "btn-active");
    btn.setMinWidth(colW);
    btn.setPrefWidth(colW);
    btn.setMaxWidth(colW);
    btn.setMinHeight(36);
    btn.setOnAction(e -> handleActionClick(actionName, inputs));
    return btn;
  }

  private void handleActionClick(String actionName, List<Map<String, Object>> inputs) {
    if ("exit".equals(actionName)) {
      onExitRequested.run();
      return;
    }
    if (inputs != null) {
      handleActionWithDialogs(actionName, inputs);
    } else {
      session.handleAction(actionName, null);
      dismissRoundEndOverlay();
    }
  }

  @SuppressWarnings("unchecked")
  private void addChipPanels(
      VBox actionPanel, List<String> chipActions, Map<String, Object> inputsMeta) {
    for (String actionName : chipActions) {
      List<Map<String, Object>> inputs =
          (List<Map<String, Object>>) inputsMeta.get(actionName);
      Node panel = ChipBettingPanel.build(
          session, chipBetting, uiText, primaryStage,
          actionName, inputs, this::formatActionLabel, this::dismissRoundEndOverlay);
      VBox.setMargin(panel, new Insets(10, 0, 0, 0));
      actionPanel.getChildren().add(panel);
    }
  }

  private void showAiThinking(VBox actionPanel) {
    ProgressIndicator indicator = new ProgressIndicator();
    indicator.setPrefSize(28, 28);
    Label label = new Label(uiText.getString("ai.thinking"));
    HBox row = new HBox(10, indicator, label);
    row.setAlignment(Pos.CENTER);
    actionPanel.getChildren().add(row);
  }

  // ---------------------------------------------------------------------------
  // AI advice
  // ---------------------------------------------------------------------------

  private Button createAskAIButton(AuthoredGameEngine engine, String playerId, double width) {
    Button btn = new Button(uiText.getString("game.askAi"));
    btn.getStyleClass().addAll("action-btn", "btn-active");
    btn.setMinWidth(width);
    btn.setPrefWidth(width);
    btn.setMaxWidth(width);
    btn.setMinHeight(36);
    btn.setDisable(llmAdviceCoordinator.isAdviceRequestInFlight());
    VBox.setMargin(btn, new Insets(8, 0, 0, 0));
    btn.setOnAction(e -> llmAdviceCoordinator.requestAdvice(
        engine,
        playerId,
        btn,
        this::handleActionWithDialogs,
        ignored -> dismissRoundEndOverlay()));
    return btn;
  }

  // ---------------------------------------------------------------------------
  // Action input dialogs
  // ---------------------------------------------------------------------------

  private void handleActionWithDialogs(String actionName, List<Map<String, Object>> inputs) {
    actionInputCollector
        .collectActionPayload(actionName, inputs, this::formatActionLabel)
        .ifPresent(data -> {
          session.handleAction(actionName, data);
          dismissRoundEndOverlay();
        });
  }

  // ---------------------------------------------------------------------------
  // Utilities
  // ---------------------------------------------------------------------------

  @SuppressWarnings("unchecked")
  private List<Map<String, Object>> resolveInputsFor(Map<String, Object> meta, String action) {
    if (meta == null || !meta.containsKey(action)) {
      return null;
    }
    return (List<Map<String, Object>>) meta.get(action);
  }

  private String formatActionLabel(String actionName) {
    String bundleKey = "action." + actionName.toLowerCase(Locale.ROOT);
    if ("raise".equalsIgnoreCase(actionName)) {
      return uiText.getString("action.bet");
    }
    if (uiText.containsKey(bundleKey)) {
      return uiText.getString(bundleKey);
    }
    return String.format(uiText.getString("game.actionFallbackFormat"), actionName);
  }

}
