package oogasalad.view.audio;

import java.util.HashMap;
import java.util.Map;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.ZoneState;

/**
 * Detects new cards or cards changing zones between table refreshes and plays card.wav. Skips the
 * first snapshot so loading the table does not trigger a burst of sounds.
 */
public final class CardMovementSoundTracker {

  private boolean baselineReady;
  private Map<String, String> lastCardZoneById = Map.of();

  /**
   * Call after rendering card zones from the given state (same moment as HandView rebuild).
   *
   * @param gameState current engine state; must not be null
   */
  public void onStateRendered(GameState gameState) {
    Map<String, String> now = buildCardZoneIndex(gameState);
    if (!baselineReady) {
      lastCardZoneById = now;
      baselineReady = true;
      return;
    }
    for (Map.Entry<String, String> e : now.entrySet()) {
      String id = e.getKey();
      String zone = e.getValue();
      String prevZone = lastCardZoneById.get(id);
      if (prevZone == null || !prevZone.equals(zone)) {
        GameSoundEffects.playCard();
      }
    }
    lastCardZoneById = new HashMap<>(now);
  }

  private static Map<String, String> buildCardZoneIndex(GameState gs) {
    Map<String, String> index = new HashMap<>();
    for (Map.Entry<String, ZoneState> ze : gs.zones().entrySet()) {
      String zoneId = ze.getKey();
      for (CardInstance ci : ze.getValue().cards()) {
        index.put(ci.instanceId(), zoneId);
      }
    }
    return index;
  }
}
