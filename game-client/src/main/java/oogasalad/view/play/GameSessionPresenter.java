package oogasalad.view.play;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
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
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Dialog;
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
import oogasalad.model.advice.LLMAdviceResult;
import oogasalad.model.ai.AIDecisionResult;
import oogasalad.model.ai.AIPlayerHandler;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.model.engine.GameplaySession;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import oogasalad.net.RemoteGameplaySession;
import oogasalad.view.betting.ChipBettingModel;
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
  private final ChipBettingModel chipBetting;
  private final ResourceBundle uiText;
  private final Stage primaryStage;
  private final ExecutorService aiExecutor;
  private final Runnable onExitRequested;

  private volatile boolean adviceRequestInFlight;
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
      ChipBettingModel chipBetting,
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

  @SuppressWarnings("unchecked")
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
    btn.setDisable(adviceRequestInFlight);
    VBox.setMargin(btn, new Insets(8, 0, 0, 0));
    btn.setOnAction(e -> requestLLMAdvice(engine, playerId, btn));
    return btn;
  }

  private void requestLLMAdvice(AuthoredGameEngine engine, String playerId, Button trigger) {
    if (adviceRequestInFlight
        || !engine.isAwaitingInput()
        || !playerId.equals(engine.pendingPlayerId())) {
      return;
    }
    List<String> legalActions = engine.allowedActions();
    if (legalActions == null || legalActions.isEmpty()) {
      return;
    }
    adviceRequestInFlight = true;
    trigger.setDisable(true);
    trigger.setText(uiText.getString("game.askAiLoading"));

    aiExecutor.execute(() -> {
      LLMAdviceResult result = engine.requestLLMAdvice(playerId, List.copyOf(legalActions));
      Platform.runLater(() -> {
        adviceRequestInFlight = false;
        trigger.setDisable(false);
        trigger.setText(uiText.getString("game.askAi"));
        if (engine.isAwaitingInput() && playerId.equals(engine.pendingPlayerId())) {
          showLLMAdviceDialog(engine, result);
        }
      });
    });
  }

  private void showLLMAdviceDialog(AuthoredGameEngine engine, LLMAdviceResult result) {
    String suggested = result.suggestedAction();
    boolean canApply = suggested != null
        && engine.allowedActions() != null
        && engine.allowedActions().contains(suggested);
    String content = buildAdviceText(result);

    if (!canApply) {
      showInfoAdviceDialog(content);
      return;
    }
    if (userChosesToApply(content)) {
      applyLLMSuggestion(engine, result, suggested);
    }
  }

  private String buildAdviceText(LLMAdviceResult result) {
    StringBuilder sb = new StringBuilder();
    sb.append(
        String.format(
            uiText.getString("game.llmAdvice.suggestedAction"),
            result.suggestedAction() == null
                ? uiText.getString("common.unknown")
                : result.suggestedAction()));
    if (result.actionData().containsKey("raiseAmount")) {
      sb.append(" ").append(result.actionData().get("raiseAmount"));
    }
    sb.append("\n").append(String.format(uiText.getString("game.llmAdvice.confidence"), result.confidence()));
    sb.append("\n\n").append(result.rationale());
    return sb.toString();
  }

  private void showInfoAdviceDialog(String content) {
    Alert info = new Alert(Alert.AlertType.INFORMATION, content, ButtonType.OK);
    info.setTitle(uiText.getString("game.llmAdvice.title"));
    info.setHeaderText(uiText.getString("game.llmAdvice.suggestionOnly"));
    styleDialog(info);
    info.showAndWait();
  }

  private boolean userChosesToApply(String content) {
    ButtonType applyChoice = new ButtonType(uiText.getString("game.llmAdvice.applySuggestion"));
    Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, content,
        applyChoice, new ButtonType(uiText.getString("game.llmAdvice.keepChoosing")));
    confirm.setTitle(uiText.getString("game.llmAdvice.title"));
    confirm.setHeaderText(uiText.getString("game.llmAdvice.applyPrompt"));
    styleDialog(confirm);
    return confirm.showAndWait()
        .filter(bt -> bt == applyChoice)
        .isPresent();
  }

  @SuppressWarnings("unchecked")
  private void applyLLMSuggestion(
      AuthoredGameEngine engine, LLMAdviceResult result, String suggested) {
    Map<String, Object> data = result.actionData().isEmpty()
        ? null : new HashMap<>(result.actionData());
    Map<String, Object> pendingInputs = engine.pendingActionInputs();
    List<Map<String, Object>> inputs = pendingInputs != null
        ? (List<Map<String, Object>>) pendingInputs.get(suggested) : null;

    if (inputs != null && !inputs.isEmpty() && (data == null || data.isEmpty())) {
      handleActionWithDialogs(suggested, inputs);
    } else {
      engine.handleAction(suggested, data);
      dismissRoundEndOverlay();
    }
  }

  // ---------------------------------------------------------------------------
  // Action input dialogs
  // ---------------------------------------------------------------------------

  private void handleActionWithDialogs(String actionName, List<Map<String, Object>> inputs) {
    Map<String, Object> data = new HashMap<>();
    String title = formatActionLabel(actionName);

    for (Map<String, Object> inputDef : inputs) {
      String name = String.valueOf(inputDef.get("name"));
      String label = inputDef.containsKey("label")
          ? String.valueOf(inputDef.get("label")) : name;

      Optional<String> value = collectInputValue(inputDef, title, label);
      if (value.isEmpty()) {
        return;
      }
      data.put(name, value.get());
    }

    session.handleAction(actionName, data);
    dismissRoundEndOverlay();
  }

  /**
   * Prompts the user for a single input value. Dispatches to the appropriate dialog based on
   * the input type declared in the game definition. Returns empty if the user cancels.
   */
  private Optional<String> collectInputValue(
      Map<String, Object> inputDef, String title, String label) {
    String type = String.valueOf(inputDef.get("type"));
    return switch (type) {
      case "card" -> collectCardChoice(inputDef, title, label);
      default -> collectEnumeratedChoice(type, title, label);
    };
  }

  private Optional<String> collectCardChoice(
      Map<String, Object> inputDef, String title, String label) {
    String zoneId = resolveZone(inputDef);
    String filter = inputDef.containsKey("filter")
        ? String.valueOf(inputDef.get("filter")) : null;
    Map<String, String> cardChoices = buildCardChoices(zoneId, filter);
    if (cardChoices.isEmpty()) {
      return Optional.of("");
    }
    return promptStringChoice(title, label, new ArrayList<>(cardChoices.keySet()))
        .map(cardChoices::get);
  }

  private Optional<String> collectEnumeratedChoice(String type, String title, String label) {
    List<String> choices = resolveInputChoices(type);
    if (choices.isEmpty()) {
      return Optional.of("");
    }
    return promptStringChoice(title, label, choices);
  }

  private Optional<String> promptStringChoice(String title, String header, List<String> choices) {
    ChoiceDialog<String> dialog = new ChoiceDialog<>(choices.getFirst(), choices);
    dialog.setTitle(title);
    dialog.setHeaderText(header);
    dialog.setContentText(uiText.getString("common.choosePrompt"));
    styleDialog(dialog);
    return dialog.showAndWait();
  }

  private String resolveZone(Map<String, Object> inputDef) {
    String playerId = session.pendingPlayerId();
    return String.valueOf(inputDef.getOrDefault("zone", "hand"))
        .replace("$player.id", playerId)
        .replace("$currentPlayer", playerId);
  }

  private Map<String, String> buildCardChoices(String zoneId, String filter) {
    Map<String, String> choices = new LinkedHashMap<>();
    GameState gs = session.gameState();
    if (!gs.hasZone(zoneId)) {
      return choices;
    }
    ExpressionEvaluator eval = session.expressionEvaluator();
    for (var ci : gs.zone(zoneId).cards()) {
      var template = gs.getCardTemplate(ci.cardTypeId());
      if (filter != null && template != null && !passesCardFilter(gs, eval, template, filter)) {
        continue;
      }
      String display = template != null ? template.name() : ci.cardTypeId();
      choices.put(
          String.format(uiText.getString("game.cardChoiceFormat"), display, ci.instanceId()),
          ci.instanceId());
    }
    return choices;
  }

  private boolean passesCardFilter(
      GameState gs,
      ExpressionEvaluator eval,
      oogasalad.model.authoring.CardTemplate template,
      String filter) {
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
    return pass;
  }

  private List<String> resolveInputChoices(String type) {
    return switch (type) {
      case "player" -> session.gameState().turnOrder().stream()
          .filter(id -> !id.equals(session.pendingPlayerId()))
          .toList();
      case "rank" -> session.gameState().definition().cardTypes().values().stream()
          .map(ct -> ct.rank()).distinct().toList();
      case "color" -> session.gameState().definition().cardTypes().values().stream()
          .map(ct -> ct.suit()).filter(s -> !"Wild".equals(s)).distinct().toList();
      default -> List.of();
    };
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

  private void styleDialog(Dialog<?> dialog) {
    if (primaryStage.getScene() != null) {
      dialog.getDialogPane().getStylesheets()
          .addAll(primaryStage.getScene().getStylesheets());
    }
  }
}
