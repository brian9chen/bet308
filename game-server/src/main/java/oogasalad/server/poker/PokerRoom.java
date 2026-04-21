package oogasalad.server.poker;

import com.google.gson.Gson;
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
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.net.poker.PokerTableSnapshot;
import oogasalad.net.poker.PokerWire;

/**
 * One heads-up table: waits for two WebSocket clients, runs a single {@link AuthoredGameEngine},
 * and broadcasts per-viewer snapshots.
 */
public final class PokerRoom {

  private static final Gson GSON = new Gson();
  private static final Type MAP_TYPE = new TypeToken<Map<String, Object>>() {}.getType();

  private final String roomId;
  private final PokerRoomManager manager;

  private final List<Seat> seats = new ArrayList<>();
  private final Map<WsContext, Seat> ctxToSeat = new ConcurrentHashMap<>();

  private AuthoredGameEngine engine;
  private List<String> playerOrder;

  PokerRoom(String roomId, PokerRoomManager manager) {
    this.roomId = roomId;
    this.manager = manager;
  }

  boolean isAbandoned() {
    synchronized (seats) {
      return seats.isEmpty();
    }
  }

  public void onOpen(WsContext ctx) {
    // Handshake only; client must send join.
  }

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
      case PokerWire.JOIN -> handleJoin(ctx, body);
      case PokerWire.PLAYER_ACTION -> handlePlayerAction(ctx, body);
      default -> sendError(ctx, "unknown_type");
    }
  }

  public void onClose(WsContext ctx) {
    Seat removed;
    boolean notifyOthers;
    synchronized (seats) {
      removed = ctxToSeat.remove(ctx);
      if (removed != null) {
        seats.remove(removed);
      }
      notifyOthers = removed != null && !seats.isEmpty();
    }
    if (notifyOthers) {
      broadcastLobby("Player left the table.");
    }
    manager.removeIfEmpty(roomId);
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
    synchronized (seats) {
      if (ctxToSeat.containsKey(ctx)) {
        sendError(ctx, "already_joined");
        return;
      }
      if (seats.size() >= 2) {
        sendError(ctx, "room_full");
        return;
      }
      String playerId = sanitizePlayerId(displayName, seats.size());
      Seat seat = new Seat(ctx, playerId, displayName);
      seats.add(seat);
      ctxToSeat.put(ctx, seat);

      JsonObject joined = new JsonObject();
      joined.addProperty("type", PokerWire.JOINED);
      joined.addProperty("roomId", roomId);
      joined.addProperty("playerId", playerId);
      joined.addProperty("slot", seats.size() - 1);
      ctx.send(GSON.toJson(joined));

      if (seats.size() < 2) {
        JsonObject waiting = new JsonObject();
        waiting.addProperty("type", "waiting");
        waiting.addProperty("message", "Waiting for second player...");
        ctx.send(GSON.toJson(waiting));
        return;
      }

      playerOrder = List.of(seats.get(0).playerId, seats.get(1).playerId);
      engine = new AuthoredGameEngine(manager.pokerDefinition(), playerOrder, new SecureRandom());
      engine.start();

      JsonObject started = new JsonObject();
      started.addProperty("type", PokerWire.GAME_STARTED);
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
      JsonObject snap = PokerTableSnapshot.buildForViewer(eng, s.playerId);
      s.ctx.send(GSON.toJson(snap));
    }
  }

  private void broadcastJson(JsonObject msg) {
    String raw = GSON.toJson(msg);
    List<Seat> copy;
    synchronized (seats) {
      copy = List.copyOf(seats);
    }
    for (Seat s : copy) {
      s.ctx.send(raw);
    }
  }

  private void broadcastLobby(String text) {
    JsonObject o = new JsonObject();
    o.addProperty("type", "lobby");
    o.addProperty("message", text);
    broadcastJson(o);
  }

  private static void sendError(WsContext ctx, String code) {
    JsonObject o = new JsonObject();
    o.addProperty("type", PokerWire.ERROR);
    o.addProperty("code", code);
    ctx.send(GSON.toJson(o));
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
