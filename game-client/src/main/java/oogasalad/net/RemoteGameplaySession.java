package oogasalad.net;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import javafx.application.Platform;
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
 */
public final class RemoteGameplaySession implements GameplaySession {

  private static final Gson GSON = new Gson();

  private final GameDefinition definition;
  /** Logical game kind agreed with the server (e.g. {@code poker}, {@code uno}). */
  private final String gameType;
  private final CopyOnWriteArrayList<Consumer<GameState>> listeners =
      new CopyOnWriteArrayList<>();
  private final Consumer<String> onError;

  private volatile GameState gameState;
  private volatile ExpressionEvaluator evaluator;
  private volatile GameTableSnapshot.InterpreterSync interpreter =
      new GameTableSnapshot.InterpreterSync(false, null, List.of(), Map.of());

  private final AtomicReference<String> localPlayerId = new AtomicReference<>();

  private GameplaySocketClient socket;
  private String displayName;

  /**
   * @param definition same JSON the server uses for this room
   * @param webSocketUri server {@code /ws/game/{roomId}} (or legacy path)
   * @param bearerToken optional auth header
   * @param displayName shown to other players; used to derive a seat id on the server
   * @param gameType server room kind ({@code poker}, {@code uno}); stored for UI / diagnostics
   * @param onError invoked on protocol or transport errors
   */
  public RemoteGameplaySession(
      GameDefinition definition,
      URI webSocketUri,
      String bearerToken,
      String displayName,
      String gameType,
      Consumer<String> onError) {
    this.definition = Objects.requireNonNull(definition, "definition");
    this.displayName = Objects.requireNonNull(displayName, "displayName").trim();
    String gt = gameType == null ? "" : gameType.trim();
    this.gameType = gt.isEmpty() ? "poker" : gt;
    this.onError = onError != null ? onError : m -> {};
    this.socket =
        new GameplaySocketClient(
            webSocketUri, bearerToken, this.displayName, this::onSocketMessage, this.onError);
  }

  /** Same as full constructor with {@code gameType = "poker"}. */
  public RemoteGameplaySession(
      GameDefinition definition,
      URI webSocketUri,
      String bearerToken,
      String displayName,
      Consumer<String> onError) {
    this(definition, webSocketUri, bearerToken, displayName, "poker", onError);
  }

  /** @return logical game kind for this session */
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
        case GameWire.JOINED -> localPlayerId.set(msg.get("playerId").getAsString());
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
        default -> { /* waiting, lobby — ignore for table sync */ }
      }
    } catch (RuntimeException ex) {
      onError.accept(ex.getMessage() != null ? ex.getMessage() : "parse_error");
    }
  }

  private void ensureGameState(List<String> playerOrder) {
    synchronized (this) {
      if (gameState == null) {
        gameState = new GameState(definition, playerOrder, new Random());
        evaluator = new ExpressionEvaluator(gameState);
      }
    }
  }

  private void notifyListeners() {
    GameState gs = gameState;
    if (gs == null) {
      return;
    }
    Platform.runLater(
        () -> {
          for (Consumer<GameState> c : listeners) {
            c.accept(gs);
          }
        });
  }

  /** Non-null after the server acknowledges {@link GameWire#JOINED}. */
  public String localPlayerId() {
    return localPlayerId.get();
  }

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

  private static final class GameplaySocketClient extends WebSocketClient {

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
      // no-op; user returns via Back
    }

    @Override
    public void onError(Exception ex) {
      onError.accept(ex.getMessage() != null ? ex.getMessage() : "websocket_error");
    }
  }
}
