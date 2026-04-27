package oogasalad.model.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Random;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.PoolDefinition;
import oogasalad.model.authoring.ZoneDefinition;
import org.junit.jupiter.api.Test;

class GameStateTest {

  private static GameDefinition minimalDefinition() {
    return new GameDefinition(
        Map.of(),
        Map.of(),
        Map.of("table", new ZoneDefinition("table", null, Map.of(), "stack", false)),
        Map.of(),
        new PlayerDefinition(null, "Player", "human", 25),
        Map.of(),
        List.of(),
        Map.of(),
        Map.of(),
        null,
        null,
        Map.of(),
        null,
        Map.of("pot", new PoolDefinition("pot", 10)));
  }

  private static GameDefinition definitionWithoutPools() {
    return new GameDefinition(
        Map.of(),
        Map.of(),
        Map.of("table", new ZoneDefinition("table", null, Map.of(), "stack", false)),
        Map.of(),
        new PlayerDefinition(null, "Player", "human", 25),
        Map.of(),
        List.of(),
        Map.of(),
        Map.of(),
        null,
        null,
        Map.of(),
        null,
        Map.of());
  }

  private static GameState newState() {
    return new GameState(minimalDefinition(), List.of("Alice"), new Random(1));
  }

  @Test
  void createCardInstance_incrementsCounter() {
    GameState state = newState();
    CardInstance a = state.createCardInstance("t1", true);
    CardInstance b = state.createCardInstance("t2", false);
    assertEquals("card_0", a.instanceId());
    assertEquals("card_1", b.instanceId());
    assertEquals(2, state.cardInstanceCounter());
  }

  @Test
  void setCardInstanceCounter_clampsNegativeToZero() {
    GameState state = newState();
    state.setCardInstanceCounter(-3);
    assertEquals(0, state.cardInstanceCounter());
    CardInstance c = state.createCardInstance("x", true);
    assertEquals("card_0", c.instanceId());
  }

  @Test
  void replaceMaps_roundTrip() {
    GameState state = newState();
    state.setVariable("k", 1);
    state.replaceVariables(Map.of("a", "b"));
    assertNull(state.getVariable("k"));
    assertEquals("b", state.getVariable("a"));

    state.setRoundResult("Alice", "win");
    state.replaceRoundResults(Map.of("Bob", "lose"));
    assertFalse(state.roundResults().containsKey("Alice"));
    assertEquals("lose", state.roundResults().get("Bob"));

    state.setSeatBettingAction("Alice", "bet", 5);
    state.replaceSeatBettingActions(Map.of());
    assertNull(state.seatBettingAction("Alice"));
  }

  @Test
  void seatBettingAction_roundTrip() {
    GameState state = newState();
    state.setSeatBettingAction("Alice", "check", null);
    GameState.SeatBettingAction act = state.seatBettingAction("Alice");
    assertNotNull(act);
    assertEquals("check", act.kind());
    assertNull(act.amount());
    state.clearSeatBettingActions();
    assertNull(state.seatBettingAction("Alice"));
  }

  @Test
  void seatBettingAction_nullPlayerId_throws() {
    GameState state = newState();
    assertThrows(NullPointerException.class, () -> state.setSeatBettingAction(null, "fold", null));
  }

  @Test
  void seatBettingActionRecord_nullKind_throws() {
    assertThrows(NullPointerException.class, () -> new GameState.SeatBettingAction(null, 3));
  }

  @Test
  void pools_addToPool_resetPools() {
    GameState state = newState();
    assertEquals(10, state.poolValue("pot"));
    state.addToPool("pot", 5);
    assertEquals(15, state.poolValue("pot"));
    state.resetPools();
    assertEquals(10, state.poolValue("pot"));
    assertTrue(state.hasPool("pot"));
  }

  @Test
  void zoneAndPlayerAccessors() {
    GameState state = newState();
    assertTrue(state.hasZone("table"));
    assertEquals("Alice", state.player("Alice").playerId());
    assertTrue(state.turnOrder().contains("Alice"));
  }

  @Test
  void unknownZone_throws() {
    GameState state = newState();
    assertThrows(IllegalArgumentException.class, () -> state.zone("missing"));
  }

  @Test
  void unknownPool_throws() {
    GameState state = newState();
    assertThrows(IllegalArgumentException.class, () -> state.poolValue("ghost"));
    assertThrows(IllegalArgumentException.class, () -> state.setPoolValue("ghost", 1));
  }

  @Test
  void definition_andGetCardTemplate_reflectDefinition() {
    GameDefinition def = minimalDefinition();
    GameState state = new GameState(def, List.of("Alice"), new Random(1));
    assertSame(def, state.definition());
    assertNull(state.getCardTemplate("missing_type"));
  }

  @Test
  void params_phase_andActivePlayer_roundTrip() {
    GameState state = newState();
    state.setParam("ante", 5);
    assertEquals(5, state.getParam("ante"));
    state.setCurrentPhase("play");
    assertEquals("play", state.currentPhase());
    state.setActivePlayerId("Alice");
    assertEquals("Alice", state.activePlayerId());
    assertNotNull(state.random());
  }

  @Test
  void clearRoundResults_removesLabels() {
    GameState state = newState();
    state.setRoundResult("Alice", "won");
    assertEquals("won", state.roundResults().get("Alice"));
    state.clearRoundResults();
    assertTrue(state.roundResults().isEmpty());
  }

  @Test
  void noPoolsInDefinition_hasPoolFalse_resetPoolsDoesNotThrow() {
    GameState state = new GameState(definitionWithoutPools(), List.of("Bob"), new Random(2));
    assertFalse(state.hasPool("pot"));
    state.resetPools();
  }

  @Test
  void setVariable_exposedViaGetAndVariablesView() {
    GameState state = newState();
    state.setVariable("x", 1);
    assertEquals(1, state.getVariable("x"));
    assertTrue(state.variables().containsKey("x"));
  }

  @Test
  void getVariable_missingName_returnsNull() {
    assertNull(newState().getVariable("nope"));
  }

  @Test
  void unknownPlayer_throws() {
    assertThrows(
        IllegalArgumentException.class, () -> newState().player("not-a-seat"));
  }

  @Test
  void zones_pools_params_turnOrder_areUnmodifiableViews() {
    GameState state = newState();
    assertThrows(UnsupportedOperationException.class, () -> state.zones().clear());
    assertThrows(UnsupportedOperationException.class, () -> state.pools().put("x", 1));
    assertThrows(UnsupportedOperationException.class, () -> state.params().put("a", 1));
    assertThrows(UnsupportedOperationException.class, () -> state.turnOrder().add("X"));
  }

  @Test
  void setPoolValue_knownPool_updatesValue() {
    GameState state = newState();
    state.setPoolValue("pot", 20);
    assertEquals(20, state.poolValue("pot"));
  }
}
