package oogasalad.server.multiplayer;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import io.javalin.websocket.WsContext;
import io.javalin.websocket.WsMessageContext;
import java.lang.reflect.Type;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.net.GameTableSnapshot;
import oogasalad.net.GameWire;

/**
 * One multiplayer table: waits for {@link RoomConfig#maxPlayers()} WebSocket clients, runs a single
 * {@link AuthoredGameEngine}, and broadcasts per-viewer snapshots. If any seated player
 * disconnects, the room closes for everyone.
 *
 * @author Brian Chen
 */
public final class GameRoom {

  private static final Logger LOG = Logger.getLogger(GameRoom.class.getName());

  private static final Gson GSON = new Gson();
  private static final Type MAP_TYPE = new TypeToken<Map<String, Object>>() {}.getType();

  private final String roomId;
  private final GameRoomManager manager;
  private final RoomConfig config;

  private final List<Seat> seats = new ArrayList<>();
  private final Map<WsContext, Seat> ctxToSeat = new ConcurrentHashMap<>();

  private final AtomicBoolean roomShutDown = new AtomicBoolean(false);

  private AuthoredGameEngine engine;
  private List<String> playerOrder;

  GameRoom(String roomId, GameRoomManager manager, RoomConfig config) {
    this.roomId = Objects.requireNonNull(roomId, "roomId");
    this.manager = Objects.requireNonNull(manager, "manager");
    this.config = Objects.requireNonNull(config, "config");
  }

  /** WebSocket connected; join is driven by the client's first {@link GameWire#JOIN} message. */
  public void onOpen(WsContext ctx) {
    // Join is message-driven.
  }

  /**
   * Handles {@link GameWire#JOIN} and {@link GameWire#PLAYER_ACTION} for this room's path.
   *
   * @param ctx Javalin message context (same session as {@link #onClose(WsContext)})
   * @param message raw JSON text from the client
   */
  public void onMessage(WsMessageContext ctx, String message) {
    JsonObject body;
    try {
      body = JsonParser.parseString(message).getAsJsonObject();
    } catch (Exception e) {
      sendError(ctx, "invalid_json");
      return;
    }
    if (!body.has("type")) {
      sendError(ctx, "missing_type");
      return;
    }
    String type = body.get("type").getAsString();
    switch (type) {
      case GameWire.JOIN -> handleJoin(ctx, body);
      case GameWire.PLAYER_ACTION -> handlePlayerAction(ctx, body);
      default -> sendError(ctx, "unknown_type");
    }
  }

  /**
   * A seated player disconnected; shuts down the whole room and notifies peers via {@link
   * GameWire#ROOM_CLOSED}.
   */
  public void onClose(WsContext ctx) {
    Seat removed;
    synchronized (seats) {
      removed = ctxToSeat.remove(ctx);
      if (removed != null) {
        seats.remove(removed);
      }
    }
    if (removed == null) {
      return;
    }
    LOG.log(
        Level.INFO,
        "[multiplayer] seat_ws_closed roomId={0} playerId={1} displayName={2} client={3}",
        new Object[] {
          roomId, removed.playerId, removed.displayName, wsClientLabel(ctx)});
    if (roomShutDown.compareAndSet(false, true)) {
      shutdownEntireRoom("player_left");
    }
  }

  private void handleJoin(WsContext ctx, JsonObject body) {
    if (!body.has("displayName")) {
      sendError(ctx, "missing_displayName");
      return;
    }
    String displayName = body.get("displayName").getAsString().trim();
    if (displayName.isEmpty()) {
      sendError(ctx, "empty_displayName");
      return;
    }
    LOG.log(
        Level.INFO,
        "[multiplayer] join_requested roomId={0} displayName={1} client={2}",
        new Object[] {roomId, displayName, wsClientLabel(ctx)});
    synchronized (seats) {
      if (ctxToSeat.containsKey(ctx)) {
        LOG.log(
            Level.INFO,
            "[multiplayer] join_denied roomId={0} code=already_joined client={1}",
            new Object[] {roomId, wsClientLabel(ctx)});
        sendError(ctx, "already_joined");
        return;
      }
      if (seats.size() >= config.maxPlayers()) {
        LOG.log(
            Level.INFO,
            "[multiplayer] join_denied roomId={0} code=room_full seated={1} max={2} client={3}",
            new Object[] {roomId, seats.size(), config.maxPlayers(), wsClientLabel(ctx)});
        sendError(ctx, "room_full");
        return;
      }
      String playerId = sanitizePlayerId(displayName, seats.size());
      Seat seat = new Seat(ctx, playerId, displayName);
      seats.add(seat);
      ctxToSeat.put(ctx, seat);

      JsonObject joined = new JsonObject();
      joined.addProperty("type", GameWire.JOINED);
      joined.addProperty("roomId", roomId);
      joined.addProperty("gameType", config.gameType());
      joined.addProperty("maxPlayers", config.maxPlayers());
      joined.addProperty("playerId", playerId);
      joined.addProperty("slot", seats.size() - 1);
      JsonArray playersSoFar = new JsonArray();
      for (Seat s : seats) {
        JsonObject p = new JsonObject();
        p.addProperty("playerId", s.playerId);
        p.addProperty("displayName", s.displayName);
        playersSoFar.add(p);
      }
      joined.add("players", playersSoFar);
      ctx.send(GSON.toJson(joined));

      LOG.log(
          Level.INFO,
          "[multiplayer] player_joined roomId={0} playerId={1} slot={2} seatedCount={3} maxPlayers={4} client={5}",
          new Object[] {
            roomId,
            playerId,
            seats.size() - 1,
            seats.size(),
            config.maxPlayers(),
            wsClientLabel(ctx)});

      broadcastLobby();
      if (seats.size() < config.maxPlayers()) {
        JsonObject waiting = new JsonObject();
        waiting.addProperty("type", "waiting");
        waiting.addProperty(
            "message",
            "Waiting for players (" + seats.size() + "/" + config.maxPlayers() + ")...");
        ctx.send(GSON.toJson(waiting));
        return;
      }

      playerOrder = new ArrayList<>();
      for (Seat s : seats) {
        playerOrder.add(s.playerId);
      }
      GameDefinition def = manager.definitionForRoom(config);
      engine = new AuthoredGameEngine(def, playerOrder, new SecureRandom());
      engine.start();

      JsonObject started = new JsonObject();
      started.addProperty("type", GameWire.GAME_STARTED);
      started.add("playerOrder", GSON.toJsonTree(playerOrder));
      broadcastJson(started);
      broadcastSnapshots();
    }
  }

  private void handlePlayerAction(WsContext ctx, JsonObject body) {
    Seat seat = ctxToSeat.get(ctx);
    if (seat == null) {
      sendError(ctx, "not_joined");
      return;
    }
    AuthoredGameEngine eng;
    synchronized (seats) {
      eng = engine;
    }
    if (eng == null) {
      sendError(ctx, "game_not_started");
      return;
    }
    if (!eng.isAwaitingInput()) {
      sendError(ctx, "not_awaiting_input");
      return;
    }
    if (!seat.playerId.equals(eng.pendingPlayerId())) {
      sendError(ctx, "not_your_turn");
      return;
    }
    if (!body.has("action")) {
      sendError(ctx, "missing_action");
      return;
    }
    String action = body.get("action").getAsString();
    Map<String, Object> data = null;
    if (body.has("data") && !body.get("data").isJsonNull()) {
      JsonElement dataEl = body.get("data");
      if (dataEl.isJsonObject()) {
        data = new LinkedHashMap<>(GSON.fromJson(dataEl, MAP_TYPE));
      }
    }
    eng.handleAction(action, data);
    broadcastSnapshots();
  }

  private void broadcastSnapshots() {
    AuthoredGameEngine eng;
    List<Seat> copy;
    synchronized (seats) {
      eng = engine;
      copy = List.copyOf(seats);
    }
    if (eng == null) {
      return;
    }
    for (Seat s : copy) {
      JsonObject snap = GameTableSnapshot.buildForViewer(eng, s.playerId);
      s.ctx.send(GSON.toJson(snap));
    }
  }

  private void broadcastJson(String raw) {
    List<Seat> copy;
    synchronized (seats) {
      copy = List.copyOf(seats);
    }
    for (Seat s : copy) {
      s.ctx.send(raw);
    }
  }

  private void broadcastJson(JsonObject msg) {
    broadcastJson(GSON.toJson(msg));
  }

  private void broadcastLobby() {
    JsonObject o = new JsonObject();
    o.addProperty("type", GameWire.LOBBY);
    o.addProperty("roomId", roomId);
    o.addProperty("gameType", config.gameType());
    o.addProperty("maxPlayers", config.maxPlayers());
    List<Seat> copy;
    synchronized (seats) {
      o.addProperty("currentPlayers", seats.size());
      copy = List.copyOf(seats);
    }
    JsonArray arr = new JsonArray();
    for (Seat s : copy) {
      JsonObject p = new JsonObject();
      p.addProperty("playerId", s.playerId);
      p.addProperty("displayName", s.displayName);
      arr.add(p);
    }
    o.add("players", arr);
    broadcastJson(o);
  }

  private void shutdownEntireRoom(String reason) {
    List<Seat> snapshot;
    synchronized (seats) {
      snapshot = List.copyOf(seats);
    }
    LOG.log(
        Level.INFO,
        "[multiplayer] room_closed roomId={0} reason={1} remainingSeatsNotified={2}",
        new Object[] {roomId, reason, snapshot.size()});
    JsonObject msg = new JsonObject();
    msg.addProperty("type", GameWire.ROOM_CLOSED);
    msg.addProperty("reason", reason);
    String raw = GSON.toJson(msg);
    for (Seat s : snapshot) {
      try {
        s.ctx.send(raw);
      } catch (RuntimeException ignored) {
      }
    }
    for (Seat s : snapshot) {
      try {
        s.ctx.closeSession();
      } catch (RuntimeException ignored) {
      }
    }
    synchronized (seats) {
      seats.clear();
      ctxToSeat.clear();
      engine = null;
    }
    manager.removeRoom(roomId);
  }

  static void sendUnknownRoom(WsContext ctx) {
    JsonObject o = new JsonObject();
    o.addProperty("type", GameWire.ERROR);
    o.addProperty("code", "unknown_room");
    ctx.send(GSON.toJson(o));
  }

  private static void sendError(WsContext ctx, String code) {
    JsonObject o = new JsonObject();
    o.addProperty("type", GameWire.ERROR);
    o.addProperty("code", code);
    ctx.send(GSON.toJson(o));
  }

  private static String wsClientLabel(WsContext ctx) {
    return "sessionId=" + ctx.sessionId() + " host=" + ctx.host();
  }

  private static String sanitizePlayerId(String displayName, int slot) {
    String base = displayName.replaceAll("[^a-zA-Z0-9_]", "_");
    if (base.isBlank()) {
      base = "player";
    }
    if (base.length() > 24) {
      base = base.substring(0, 24);
    }
    return base + "_" + slot;
  }

  private record Seat(WsContext ctx, String playerId, String displayName) {

    Seat {
      Objects.requireNonNull(ctx);
      Objects.requireNonNull(playerId);
      Objects.requireNonNull(displayName);
    }
  }
}
