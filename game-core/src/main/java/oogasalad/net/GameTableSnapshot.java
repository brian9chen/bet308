package oogasalad.net;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import oogasalad.model.engine.GameplaySession;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import oogasalad.model.runtime.ZoneState;

/**
 * Builds per-viewer JSON snapshots on the server and applies them to a local {@link GameState}
 * mirror on the client. Works for any game that uses standard zones (e.g. per-player {@code
 * hand_*}).
 *
 * @author Brian Chen
 */
public final class GameTableSnapshot {

  private static final Gson GSON = new GsonBuilder().create();
  private static final Type MAP_STRING_OBJECT = new TypeToken<Map<String, Object>>() {}.getType();
  private static final Type MAP_STRING_STRING = new TypeToken<Map<String, String>>() {}.getType();
  private static final String HAND_PREFIX = "hand_";
  /**
   * Stand-in {@code cardTypeId} when the server omits {@code t} for redacted face-down cards in
   * another player's hand. Game-agnostic (not a real deck id); views should show a card back when
   * {@code u} is false.
   */
  public static final String REDACTED_CARD_TYPE_ID = "__redacted__";

  private GameTableSnapshot() {}

  public record InterpreterSync(
      boolean awaitingInput,
      String pendingPlayerId,
      List<String> allowedActions,
      Map<String, Object> pendingActionInputs) {

    static InterpreterSync fromSnapshot(JsonObject snap) {
      JsonObject interp = snap.getAsJsonObject("interpreter");
      boolean awaiting = interp.get("awaitingInput").getAsBoolean();
      String pending =
          interp.has("pendingPlayerId") && !interp.get("pendingPlayerId").isJsonNull()
              ? interp.get("pendingPlayerId").getAsString()
              : null;
      List<String> allowed = new ArrayList<>();
      if (interp.has("allowedActions") && interp.get("allowedActions").isJsonArray()) {
        JsonArray arr = interp.getAsJsonArray("allowedActions");
        for (JsonElement e : arr) {
          allowed.add(e.getAsString());
        }
      }
      Map<String, Object> inputs = null;
      if (interp.has("pendingActionInputs")
          && !interp.get("pendingActionInputs").isJsonNull()) {
        inputs = GSON.fromJson(interp.get("pendingActionInputs"), MAP_STRING_OBJECT);
      }
      return new InterpreterSync(awaiting, pending, allowed, inputs);
    }
  }

  /**
   * Serializes authoritative engine state for one viewer (hole cards redacted for others).
   *
   * @param session authoritative gameplay session
   * @param viewerPlayerId seat receiving this payload
   * @return JSON object with {@link GameWire#SNAPSHOT} type
   */
  public static JsonObject buildForViewer(GameplaySession session, String viewerPlayerId) {
    GameState s = session.gameState();
    JsonObject root = new JsonObject();
    root.addProperty("type", GameWire.SNAPSHOT);
    root.addProperty("viewerPlayerId", viewerPlayerId);
    root.addProperty("cardInstanceCounter", s.cardInstanceCounter());
    root.addProperty("currentPhase", s.currentPhase());
    if (s.activePlayerId() != null) {
      root.addProperty("activePlayerId", s.activePlayerId());
    } else {
      root.add("activePlayerId", JsonNull.INSTANCE);
    }

    JsonObject interp = new JsonObject();
    interp.addProperty("awaitingInput", session.isAwaitingInput());
    if (session.pendingPlayerId() != null) {
      interp.addProperty("pendingPlayerId", session.pendingPlayerId());
    } else {
      interp.add("pendingPlayerId", JsonNull.INSTANCE);
    }
    List<String> allowed = session.allowedActions();
    interp.add("allowedActions", GSON.toJsonTree(allowed == null ? List.of() : allowed));
    interp.add("pendingActionInputs", GSON.toJsonTree(session.pendingActionInputs()));
    root.add("interpreter", interp);

    root.add("variables", GSON.toJsonTree(new LinkedHashMap<>(s.variables())));
    root.add("pools", GSON.toJsonTree(new LinkedHashMap<>(s.pools())));

    JsonObject players = new JsonObject();
    for (PlayerState ps : s.players().values()) {
      JsonObject one = new JsonObject();
      one.addProperty("balance", ps.balance());
      one.addProperty("currentBet", ps.currentBet());
      one.addProperty("score", ps.score());
      one.addProperty("active", ps.isActive());
      one.addProperty("role", ps.role());
      one.addProperty("type", ps.type());
      players.add(ps.playerId(), one);
    }
    root.add("players", players);

    JsonObject zones = new JsonObject();
    for (Map.Entry<String, ZoneState> e : s.zones().entrySet()) {
      String zoneId = e.getKey();
      zones.add(zoneId, serializeZone(s, zoneId, e.getValue(), viewerPlayerId));
    }
    root.add("zones", zones);

    JsonObject results = new JsonObject();
    for (Map.Entry<String, String> e : s.roundResults().entrySet()) {
      results.addProperty(e.getKey(), e.getValue());
    }
    root.add("roundResults", results);

    JsonObject seatBet = new JsonObject();
    for (String pid : s.players().keySet()) {
      GameState.SeatBettingAction action = s.seatBettingAction(pid);
      if (action == null) {
        continue;
      }
      JsonObject one = new JsonObject();
      one.addProperty("kind", action.kind());
      if (action.amount() != null) {
        one.addProperty("amount", action.amount());
      } else {
        one.add("amount", JsonNull.INSTANCE);
      }
      seatBet.add(pid, one);
    }
    root.add("seatBettingActions", seatBet);

    return root;
  }

  private static JsonArray serializeZone(
      GameState s, String zoneId, ZoneState zone, String viewerPlayerId) {
    JsonArray arr = new JsonArray();
    String owner = handOwner(zoneId);
    for (CardInstance ci : zone.cards()) {
      JsonObject c = new JsonObject();
      c.addProperty("i", ci.instanceId());
      boolean redact =
          owner != null
              && !owner.equals(viewerPlayerId)
              && !ci.isFaceUp();
      if (redact) {
        c.add("t", JsonNull.INSTANCE);
      } else {
        c.addProperty("t", ci.cardTypeId());
      }
      c.addProperty("u", ci.isFaceUp());
      arr.add(c);
    }
    return arr;
  }

  private static String handOwner(String zoneId) {
    if (!zoneId.startsWith(HAND_PREFIX)) {
      return null;
    }
    return zoneId.substring(HAND_PREFIX.length());
  }

  /**
   * Overwrites {@code gs} from a snapshot produced by {@link #buildForViewer}.
   *
   * @param gs client mirror (same definition / player order as server)
   * @param snap snapshot JSON
   * @return interpreter fields needed for {@link oogasalad.model.engine.GameplaySession} sync
   */
  public static InterpreterSync applySnapshotToGameState(GameState gs, JsonObject snap) {
    gs.setCardInstanceCounter(snap.get("cardInstanceCounter").getAsInt());
    gs.setCurrentPhase(snap.get("currentPhase").getAsString());
    if (snap.has("activePlayerId") && !snap.get("activePlayerId").isJsonNull()) {
      gs.setActivePlayerId(snap.get("activePlayerId").getAsString());
    } else {
      gs.setActivePlayerId(null);
    }

    Map<String, Object> vars = GSON.fromJson(snap.get("variables"), MAP_STRING_OBJECT);
    gs.replaceVariables(vars);

    JsonObject pools = snap.getAsJsonObject("pools");
    for (String k : pools.keySet()) {
      if (gs.hasPool(k)) {
        gs.setPoolValue(k, pools.get(k).getAsInt());
      }
    }

    JsonObject pl = snap.getAsJsonObject("players");
    for (String pid : pl.keySet()) {
      JsonObject po = pl.getAsJsonObject(pid);
      PlayerState ps = gs.player(pid);
      ps.setBalance(po.get("balance").getAsInt());
      ps.setCurrentBet(po.get("currentBet").getAsInt());
      ps.setScore(po.get("score").getAsInt());
      ps.setActive(po.get("active").getAsBoolean());
    }

    JsonObject zones = snap.getAsJsonObject("zones");
    for (Map.Entry<String, JsonElement> e : zones.entrySet()) {
      String zid = e.getKey();
      if (!gs.hasZone(zid)) {
        continue;
      }
      ZoneState z = gs.zone(zid);
      z.clear();
      JsonArray arr = e.getValue().getAsJsonArray();
      for (JsonElement el : arr) {
        JsonObject c = el.getAsJsonObject();
        String iid = c.get("i").getAsString();
        String tid =
            c.has("t") && !c.get("t").isJsonNull()
                ? c.get("t").getAsString()
                : REDACTED_CARD_TYPE_ID;
        boolean up = c.get("u").getAsBoolean();
        z.addToBottom(new CardInstance(iid, tid, up));
      }
    }

    Map<String, String> rr = GSON.fromJson(snap.get("roundResults"), MAP_STRING_STRING);
    gs.replaceRoundResults(rr != null ? rr : Map.of());

    Map<String, GameState.SeatBettingAction> actions = new LinkedHashMap<>();
    String seatActionsKey = snap.has("seatBettingActions") ? "seatBettingActions"
        : snap.has("seatBettingDisplays") ? "seatBettingDisplays" : null;
    if (seatActionsKey != null) {
      JsonObject sb = snap.getAsJsonObject(seatActionsKey);
      for (String k : sb.keySet()) {
        JsonObject d = sb.getAsJsonObject(k);
        Integer amt = (d.has("amount") && !d.get("amount").isJsonNull())
            ? d.get("amount").getAsInt() : null;
        actions.put(k, new GameState.SeatBettingAction(d.get("kind").getAsString(), amt));
      }
    }
    gs.replaceSeatBettingActions(actions);

    return InterpreterSync.fromSnapshot(snap);
  }
}
