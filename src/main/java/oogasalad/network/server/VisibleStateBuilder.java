package oogasalad.network.server;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.engine.AuthoredGameEngine;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import oogasalad.network.protocol.ClientRuntimeStateSnapshot;
import oogasalad.network.protocol.WireCardDto;
import oogasalad.network.protocol.WirePlayerDto;

/** @author Lydia Jung */
public final class VisibleStateBuilder {

  private static final String VISIBILITY_FACE_UP = "faceup";
  private static final String VISIBILITY_FACE_DOWN = "facedown";
  private static final String VISIBILITY_OWNER_ONLY = "owneronly";

  private VisibleStateBuilder() {}

  public static ClientRuntimeStateSnapshot build(
      GameState gs, AuthoredGameEngine engine, String viewerPlayerId) {
    Objects.requireNonNull(gs, "gs");
    Objects.requireNonNull(engine, "engine");
    Objects.requireNonNull(viewerPlayerId, "viewerPlayerId");

    ClientRuntimeStateSnapshot snap = new ClientRuntimeStateSnapshot();
    snap.setCurrentPhase(gs.currentPhase());
    snap.setActivePlayerId(gs.activePlayerId());
    snap.setTurnOrder(new ArrayList<>(gs.turnOrder()));

    Map<String, List<WireCardDto>> zoneCards = new LinkedHashMap<>();
    Map<String, ZoneDefinition> zoneDefs = gs.definition().zones();
    for (String zoneId : gs.zones().keySet()) {
      List<WireCardDto> list = new ArrayList<>();
      for (CardInstance ci : gs.zone(zoneId).cards()) {
        list.add(toWireCard(zoneId, ci, zoneDefs, viewerPlayerId));
      }
      zoneCards.put(zoneId, list);
    }
    snap.setZoneCards(zoneCards);

    Map<String, WirePlayerDto> players = new LinkedHashMap<>();
    for (var e : gs.players().entrySet()) {
      PlayerState ps = e.getValue();
      players.put(
          ps.playerId(),
          new WirePlayerDto(
              ps.playerId(),
              ps.role(),
              ps.type(),
              ps.balance(),
              ps.currentBet(),
              ps.score(),
              ps.isActive()));
    }
    snap.setPlayers(players);

    snap.setVariables(new LinkedHashMap<>(gs.variables()));
    snap.setParams(new LinkedHashMap<>(gs.params()));
    snap.setPools(new LinkedHashMap<>(gs.pools()));
    snap.setRoundResults(new LinkedHashMap<>(gs.roundResults()));

    Map<String, Map<String, Object>> seatBet = new LinkedHashMap<>();
    for (String pid : gs.players().keySet()) {
      GameState.SeatBettingDisplay disp = gs.seatBettingDisplay(pid);
      if (disp != null) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("kind", disp.kind());
        row.put("amount", disp.amount());
        seatBet.put(pid, row);
      }
    }
    snap.setSeatBettingByPlayer(seatBet);

    snap.setAwaitingInput(engine.isAwaitingInput());
    snap.setPendingPlayerId(engine.pendingPlayerId());
    snap.setAllowedActions(
        engine.allowedActions() == null ? List.of() : new ArrayList<>(engine.allowedActions()));
    Map<String, Object> pending = engine.pendingActionInputs();
    snap.setPendingActionInputs(pending == null ? Map.of() : new LinkedHashMap<>(pending));

    return snap;
  }

  private static WireCardDto toWireCard(
      String zoneId,
      CardInstance ci,
      Map<String, ZoneDefinition> zoneDefs,
      String viewerPlayerId) {
    String visibilityMode = resolveVisibilityMode(zoneId, zoneDefs);
    String owner = ownerPlayerId(zoneId, zoneDefs);
    if (VISIBILITY_FACE_UP.equals(visibilityMode)) {
      return new WireCardDto(ci.instanceId(), ci.cardTypeId(), true);
    }
    if (VISIBILITY_FACE_DOWN.equals(visibilityMode)) {
      return new WireCardDto(ci.instanceId(), null, false);
    }
    if (VISIBILITY_OWNER_ONLY.equals(visibilityMode)) {
      if (viewerPlayerId.equals(owner)) {
        return new WireCardDto(ci.instanceId(), ci.cardTypeId(), true);
      }
      return new WireCardDto(ci.instanceId(), null, false);
    }
    return new WireCardDto(ci.instanceId(), ci.cardTypeId(), ci.isFaceUp());
  }

  private static String resolveVisibilityMode(String zoneId, Map<String, ZoneDefinition> zoneDefs) {
    if (zoneDefs == null) {
      return "";
    }
    for (ZoneDefinition zd : zoneDefs.values()) {
      if ((zd.perPlayer() && zoneId.startsWith(zd.id() + "_")) || zd.id().equals(zoneId)) {
        Object vis = zd.visibility() != null ? zd.visibility().get("default") : null;
        return vis == null ? "" : String.valueOf(vis).toLowerCase(Locale.ROOT);
      }
    }
    return "";
  }

  private static String ownerPlayerId(String zoneId, Map<String, ZoneDefinition> zoneDefs) {
    if (zoneDefs == null) {
      return null;
    }
    for (ZoneDefinition zd : zoneDefs.values()) {
      if (zd.perPlayer() && zoneId.startsWith(zd.id() + "_")) {
        return zoneId.substring(zd.id().length() + 1);
      }
    }
    return null;
  }
}
