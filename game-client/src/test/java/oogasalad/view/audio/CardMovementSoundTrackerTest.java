package oogasalad.view.audio;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.Map;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.ZoneState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CardMovementSoundTrackerTest {

  @BeforeEach
  void muteSounds() {
    GameSoundEffects.setSoundEffectsEnabled(false);
  }

  @AfterEach
  void restoreSounds() {
    GameSoundEffects.setSoundEffectsEnabled(true);
  }

  @Test
  void onStateRendered_firstCall_onlyEstablishesBaseline() {
    CardMovementSoundTracker tracker = new CardMovementSoundTracker();
    GameState gs = mock(GameState.class);
    ZoneState zone = new ZoneState("hand");
    zone.addToTop(new CardInstance("c1", "ace_spades", true));
    Map<String, ZoneState> zones = new LinkedHashMap<>(Map.of("hand", zone));
    when(gs.zones()).thenReturn(zones);
    assertDoesNotThrow(() -> tracker.onStateRendered(gs));
  }

  @Test
  void onStateRendered_cardMovesZone_secondPassDoesNotThrow() {
    CardMovementSoundTracker tracker = new CardMovementSoundTracker();
    GameState gs = mock(GameState.class);
    Map<String, ZoneState> zones = new LinkedHashMap<>();

    ZoneState hand = new ZoneState("hand");
    hand.addToTop(new CardInstance("c1", "ace_spades", true));
    zones.put("hand", hand);
    when(gs.zones()).thenReturn(zones);

    tracker.onStateRendered(gs);

    CardInstance moved = hand.drawFromTop();
    ZoneState table = new ZoneState("table");
    table.addToTop(moved);
    zones.clear();
    zones.put("hand", new ZoneState("hand"));
    zones.put("table", table);

    assertDoesNotThrow(() -> tracker.onStateRendered(gs));
  }

  @Test
  void onStateRendered_identicalLayoutTwiceAfterBaseline_noThrow() {
    CardMovementSoundTracker tracker = new CardMovementSoundTracker();
    GameState gs = mock(GameState.class);
    ZoneState z = new ZoneState("z");
    z.addToTop(new CardInstance("c1", "t", true));
    Map<String, ZoneState> zones = new LinkedHashMap<>(Map.of("z", z));
    when(gs.zones()).thenReturn(zones);
    tracker.onStateRendered(gs);
    assertDoesNotThrow(() -> tracker.onStateRendered(gs));
  }
}
