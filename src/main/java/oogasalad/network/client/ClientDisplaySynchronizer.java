package oogasalad.network.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import oogasalad.network.protocol.ClientRuntimeStateSnapshot;
import oogasalad.network.protocol.NetworkDisplayCards;
import oogasalad.network.protocol.WireCardDto;
import oogasalad.network.protocol.WirePlayerDto;

/**
 * @author Lydia Jung
 */
public final class ClientDisplaySynchronizer {

  private ClientDisplaySynchronizer() {}

  public static void apply(GameState state, ClientRuntimeStateSnapshot snap) {
    Objects.requireNonNull(state, "state");
    Objects.requireNonNull(snap, "snap");

    state.setCurrentPhase(snap.getCurrentPhase());
    state.setActivePlayerId(snap.getActivePlayerId());

    state.clearVariables();
    for (var e : snap.getVariables().entrySet()) {
      state.setVariable(e.getKey(), e.getValue());
    }

    for (var e : snap.getParams().entrySet()) {
      state.setParam(e.getKey(), e.getValue());
    }

    state.clearRoundResults();
    for (var e : snap.getRoundResults().entrySet()) {
      state.setRoundResult(e.getKey(), e.getValue());
    }

    state.clearSeatBettingDisplays();
    for (var e : snap.getSeatBettingByPlayer().entrySet()) {
      Map<String, Object> m = e.getValue();
      if (m == null) {
        continue;
      }
      String kind = String.valueOf(m.get("kind"));
      Integer amount = null;
      Object rawAmt = m.get("amount");
      if (rawAmt instanceof Number n) {
        amount = n.intValue();
      }
      state.setSeatBettingDisplay(e.getKey(), kind, amount);
    }

    for (var e : snap.getPools().entrySet()) {
      state.setPoolValue(e.getKey(), e.getValue());
    }

    for (var e : snap.getPlayers().entrySet()) {
      WirePlayerDto w = e.getValue();
      if (w == null) {
        continue;
      }
      PlayerState ps = state.player(w.playerId());
      ps.setBalance(w.balance());
      ps.setCurrentBet(w.currentBet());
      ps.setScore(w.score());
      ps.setActive(w.active());
    }

    for (var e : snap.getZoneCards().entrySet()) {
      String zoneId = e.getKey();
      if (!state.hasZone(zoneId)) {
        continue;
      }
      List<CardInstance> cards = new ArrayList<>();
      List<WireCardDto> wire = e.getValue();
      if (wire != null) {
        for (WireCardDto wc : wire) {
          if (wc == null) {
            continue;
          }
          String type =
              wc.cardTypeId() == null || wc.cardTypeId().isBlank()
                  ? NetworkDisplayCards.HIDDEN_TYPE_ID
                  : wc.cardTypeId();
          cards.add(new CardInstance(wc.instanceId(), type, wc.faceUp()));
        }
      }
      state.replaceZoneCards(zoneId, cards);
    }
  }
}
