package oogasalad.net;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.engine.GameplaySession;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;
import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;

/**
 * Client-side mirror of a multiplayer authored game: applies server snapshots and sends actions
 * over the WebSocket opened by {@link #start()}.
 *
 * @author Brian Chen
 * @author Andrew Li
 */
public final class RemoteGameplaySession implements GameplaySession {

  private static final Gson GSON = new Gson();

  /**
   * May be null until {@link GameWire#JOINED} if the client only knows the room id (join flow).
   * Otherwise the host can preload the matching file from {@link NetworkGameDefinitions}.
   */
  private volatile GameDefinition definition;

  /** Authoritative game kind from the server; updated on {@link GameWire#JOINED}. */
  private volatile String gameType;

  private final CopyOnWriteArrayList<Consumer<GameState>> listeners =
      new CopyOnWriteArrayList<>();
  private final CopyOnWriteArrayList<Consumer<JsonObject>> lobbyListeners =
      new CopyOnWriteArrayList<>();
  private final Consumer<String> onError;
  /** Runs listener notifications on the thread appropriate for UI updates. */
  private final Consumer<Runnable> uiRunner;

  private volatile GameState gameState;
  private volatile ExpressionEvaluator evaluator;
  private volatile GameTableSnapshot.InterpreterSync interpreter =
      new GameTableSnapshot.InterpreterSync(false, null, List.of(), Map.of());

  private final AtomicReference<String> localPlayerId = new AtomicReference<>();
  private final AtomicBoolean disconnectNotified = new AtomicBoolean(false);

  private GameplaySocketClient socket;
  private String displayName;

  /**
   * Full constructor.
   *
   * @param definitionOrNull preloaded definition when the client already knows {@code gameType}
   *     (e.g. host); otherwise null and the definition is loaded from {@link
   *     NetworkGameDefinitions} using the server's {@code gameType} in {@link GameWire#JOINED}
   * @param webSocketUri server {@code /ws/game/{roomId}}
   * @param bearerToken optional auth header
   * @param displayName shown to other players; used to derive a seat id on the server
   * @param gameTypeHint used for {@link #gameType()} until JOINED (e.g. {@code poker})
   * @param onError invoked on protocol or transport errors
   * @param uiRunner controls which thread state and lobby listeners are notified on. Pass
   *     {@code Platform::runLater} from the JavaFX app layer to dispatch onto the FX thread;
   *     pass {@code Runnable::run} for direct (synchronous) dispatch in tests or non-FX
   *     environments.
   */
  public RemoteGameplaySession(
      GameDefinition definitionOrNull,
      URI webSocketUri,
      String bearerToken,
      String displayName,
      String gameTypeHint,
      Consumer<String> onError,
      Consumer<Runnable> uiRunner) {
    this.definition = definitionOrNull;
    this.displayName = Objects.requireNonNull(displayName, "displayName").trim();
    String gt = gameTypeHint == null ? "" : gameTypeHint.trim();
    this.gameType = gt.isEmpty() ? "poker" : gt;
    this.onError = onError != null ? onError : m -> {};
    this.uiRunner = Objects.requireNonNull(uiRunner, "uiRunner");
    this.socket =
        new GameplaySocketClient(
            webSocketUri, bearerToken, this.displayName, this::onSocketMessage, this.onError);
  }

  /** @return server-confirmed game kind after JOINED, else the constructor hint */
  public String gameType() {
    return gameType;
  }

  /** Opens the socket and sends {@link GameWire#JOIN}. */
  public void start() {
    socket.connect();
  }

  private void onSocketMessage(String raw) {
    try {
      JsonObject msg = JsonParser.parseString(raw).getAsJsonObject();
      String type = msg.get("type").getAsString();
      switch (type) {
        case GameWire.JOINED -> handleJoined(msg);
        case GameWire.GAME_STARTED -> {
          List<String> order = new ArrayList<>();
          for (JsonElement e : msg.getAsJsonArray("playerOrder")) {
            order.add(e.getAsString());
          }
          ensureGameState(order);
        }
        case GameWire.SNAPSHOT -> {
          if (gameState == null) {
            return;
          }
          interpreter = GameTableSnapshot.applySnapshotToGameState(gameState, msg);
          notifyListeners();
        }
        case GameWire.ERROR -> {
          String code = msg.has("code") ? msg.get("code").getAsString() : "error";
          onError.accept(code);
        }
        case GameWire.ROOM_CLOSED -> {
          String reason =
              msg.has("reason") ? msg.get("reason").getAsString() : GameWire.ROOM_CLOSED;
          notifyDisconnectOnce(reason);
        }
        case GameWire.LOBBY -> notifyLobby(msg);
        default -> { /* waiting */ }
      }
    } catch (RuntimeException ex) {
      onError.accept(throwableMessageOrFallbackWhenAbsent(ex, "parse_error"));
    }
  }

  private void handleJoined(JsonObject msg) {
    if (!msg.has("gameType")) {
      onError.accept("missing_gameType");
      return;
    }
    String serverGt = msg.get("gameType").getAsString();
    gameType = serverGt;
    if (definition == null) {
      try {
        definition = NetworkGameDefinitions.load(serverGt);
      } catch (IOException e) {
        onError.accept("load_definition_failed");
        return;
      }
    }
    localPlayerId.set(msg.get("playerId").getAsString());
  }

  private void ensureGameState(List<String> playerOrder) {
    GameDefinition def = definition;
    if (def == null) {
      onError.accept("definition_not_ready");
      return;
    }
    synchronized (this) {
      if (gameState == null) {
        gameState = new GameState(def, playerOrder, new Random());
        evaluator = new ExpressionEvaluator(gameState);
      }
    }
  }

  private void notifyListeners() {
    GameState gs = gameState;
    if (gs == null) {
      return;
    }
    notifyOnUiThread(listeners, gs);
  }

  private void notifyLobby(JsonObject lobbyMsg) {
    notifyOnUiThread(lobbyListeners, lobbyMsg);
  }

  private <T> void notifyOnUiThread(List<Consumer<T>> targetListeners, T payload) {
    uiRunner.accept(
        () -> {
          for (Consumer<T> listener : targetListeners) {
            listener.accept(payload);
          }
        });
  }

  /**
   * Invokes the same handler as inbound WebSocket text (for unit tests; do not use with a live
   * socket).
   */
  void deliverTestMessage(String raw) {
    onSocketMessage(raw);
  }

  private void notifyDisconnectOnce(String reason) {
    if (disconnectNotified.compareAndSet(false, true)) {
      onError.accept(reason);
    }
  }

  /**
   * Receives {@link GameWire#LOBBY} payloads (seating counts, player list) on the thread determined
   * by the {@code uiRunner} supplied at construction time.
   */
  public void addLobbyListener(Consumer<JsonObject> listener) {
    lobbyListeners.add(Objects.requireNonNull(listener, "listener"));
  }

  /** Non-null after the server acknowledges {@link GameWire#JOINED}. */
  public String localPlayerId() {
    return localPlayerId.get();
  }

  /**
   * Returns whether the server has started the game and sent enough state to render.
   *
   * @return true when game state and expression evaluation are available
   */
  @Override
  public boolean hasRenderableState() {
    return gameState != null;
  }

  @Override
  public GameState gameState() {
    return Objects.requireNonNull(gameState, "game not started yet");
  }

  @Override
  public ExpressionEvaluator expressionEvaluator() {
    return Objects.requireNonNull(evaluator, "game not started yet");
  }

  @Override
  public boolean isAwaitingInput() {
    return interpreter.awaitingInput();
  }

  @Override
  public String pendingPlayerId() {
    return interpreter.pendingPlayerId();
  }

  @Override
  public List<String> allowedActions() {
    return interpreter.allowedActions();
  }

  @Override
  public Map<String, Object> pendingActionInputs() {
    return interpreter.pendingActionInputs();
  }

  @Override
  public void handleAction(String action, Map<String, Object> data) {
    JsonObject o = new JsonObject();
    o.addProperty("type", GameWire.PLAYER_ACTION);
    o.addProperty("action", action);
    o.add("data", GSON.toJsonTree(data));
    socket.send(o.toString());
  }

  @Override
  public void addStateListener(Consumer<GameState> listener) {
    listeners.add(Objects.requireNonNull(listener, "listener"));
  }

  @Override
  public void closeSession() {
    try {
      socket.close();
    } catch (RuntimeException ignored) {
    }
  }

  static String throwableMessageOrFallbackWhenAbsent(
      Throwable throwable, String fallbackWhenMessageIsNull) {
    String message = throwable.getMessage();
    return message != null ? message : fallbackWhenMessageIsNull;
  }

  private final class GameplaySocketClient extends WebSocketClient {

    private final String joinDisplayName;
    private final Consumer<String> onMessage;
    private final Consumer<String> onError;

    GameplaySocketClient(
        URI uri,
        String bearerToken,
        String joinDisplayName,
        Consumer<String> onMessage,
        Consumer<String> onError) {
      super(
          uri,
          bearerToken == null || bearerToken.isBlank()
              ? Map.of()
              : Map.of("Authorization", "Bearer " + bearerToken));
      this.joinDisplayName = joinDisplayName;
      this.onMessage = onMessage;
      this.onError = onError;
    }

    @Override
    public void onOpen(ServerHandshake handshake) {
      JsonObject join = new JsonObject();
      join.addProperty("type", GameWire.JOIN);
      join.addProperty("displayName", joinDisplayName);
      send(join.toString());
    }

    @Override
    public void onMessage(String message) {
      onMessage.accept(message);
    }

    @Override
    public void onClose(int code, String reason, boolean remote) {
      if (!remote) {
        return;
      }
      String closeReason = (reason == null || reason.isBlank())
          ? "websocket_closed_" + code
          : reason.trim();
      notifyDisconnectOnce(GameWire.ROOM_CLOSED + ": " + closeReason);
    }

    @Override
    public void onError(Exception ex) {
      if (disconnectNotified.get()) {
        return;
      }
      onError.accept(throwableMessageOrFallbackWhenAbsent(ex, "websocket_error"));
    }
  }
}
