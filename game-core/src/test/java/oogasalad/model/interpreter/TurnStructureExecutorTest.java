package oogasalad.model.interpreter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.TurnStructure;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.ZoneState;
import org.junit.jupiter.api.Test;

/**
 * Exercises non-registry paths on {@link TurnStructureExecutor} (turn index, flags, draw penalty).
 */
class TurnStructureExecutorTest {

  @Test
  void initializeTurnVariables_setsIndexGameOverAndOptionalVarNames() {
    GameState state = emptyState();
    TurnStructure ts =
        new TurnStructure(
            "roundRobin",
            "dirVar",
            "skipVar",
            "pen",
            Map.of("go", new TurnStructure.TurnAction(
                null, null, null, false, false, true)),
            null, null, null);
    newExecutor(state).initializeTurnVariables(ts);
    assertEquals(0, state.getVariable("turnIndex"));
    assertEquals(false, state.getVariable("gameOver"));
    assertEquals("", state.getVariable("winnerPlayer"));
    assertEquals(1, state.getVariable("dirVar"));
    assertEquals(false, state.getVariable("skipVar"));
    assertEquals(0, state.getVariable("pen"));
  }

  @Test
  void currentPlayerId_emptyTurnOrder_isEmptyString() {
    GameDefinition def =
        new GameDefinition(
            Map.of(), Map.of(), onlyTableZone(), Map.of(), null, Map.of(), List.of(), Map.of());
    GameState state = new GameState(def, List.of(), new Random(0));
    state.setVariable("turnIndex", 0);
    assertEquals("", newExecutor(state).currentPlayerId());
  }

  @Test
  void isGameOver_trueOnlyWhenVariableBooleanTrue() {
    GameState state = emptyState();
    TurnStructureExecutor ex = newExecutor(state);
    assertFalse(ex.isGameOver());
    state.setVariable("gameOver", "no");
    assertFalse(ex.isGameOver());
    state.setVariable("gameOver", true);
    assertTrue(ex.isGameOver());
  }

  @Test
  void advanceTurn_usesDirectionVariable() {
    GameState state = emptyState();
    state.setVariable("turnIndex", 1);
    state.setVariable("d", -1);
    TurnStructure ts =
        new TurnStructure("roundRobin", "d", null, null, Map.of(), null, null, null);
    newExecutor(state).advanceTurn(ts);
    assertEquals(0, state.getVariable("turnIndex"));
  }

  @Test
  void checkAndHandleSkip_nullSkipVariable_returnsFalse() {
    GameState state = emptyState();
    state.setVariable("turnIndex", 0);
    TurnStructure ts = new TurnStructure("roundRobin", null, null, null, Map.of(), null, null, null);
    assertFalse(newExecutor(state).checkAndHandleSkip(ts));
  }

  @Test
  void checkAndHandleSkip_skipTrue_consumesAndAdvances() {
    GameState state = emptyState();
    state.setVariable("turnIndex", 0);
    state.setVariable("sk", true);
    TurnStructure ts = new TurnStructure("roundRobin", null, "sk", null, Map.of(), null, null, null);
    assertTrue(newExecutor(state).checkAndHandleSkip(ts));
    assertEquals(false, state.getVariable("sk"));
  }

  @Test
  void getAllowedActions_nullTurnActions_returnsEmptyList() {
    assertTrue(
        newExecutor(emptyState())
            .getAllowedActions(
                new TurnStructure("roundRobin", null, null, null, null, null, null, null),
                "Alice")
            .isEmpty());
  }

  @Test
  void getActionInputs_nullTurnActions_returnsNull() {
    assertNull(
        newExecutor(emptyState())
            .getActionInputs(
                new TurnStructure("roundRobin", null, null, null, null, null, null, null),
                "Alice"));
  }

  @Test
  void executeTurnAction_unknownName_returnsFalse() {
    assertFalse(
        newExecutor(emptyState())
            .executeTurnAction(turnWithOnlyPass(), "missing", "Alice", Map.of()));
  }

  @Test
  void executeAiTurn_nullStrategy_picksFirstEndingAction() {
    GameState state = emptyState();
    TurnStructure ts =
        new TurnStructure(
            "roundRobin",
            null, null, null,
            new LinkedHashMap<>(
                Map.of(
                    "a", new TurnStructure.TurnAction(null, null, null, false, false, false),
                    "b", new TurnStructure.TurnAction(null, null, null, false, false, true))),
            null, null, null);
    String out = newExecutor(state).executeAiTurn(ts, null, "Alice");
    assertEquals("b", out);
  }

  @Test
  void checkAndHandleDrawPenalty_movesCardsAndClearsCount() {
    GameState state = stateWithDrawPileAndHand();
    state.setVariable("turnIndex", 0);
    state.setVariable("penal", 2);
    TurnStructure ts =
        new TurnStructure("roundRobin", "dir", null, "penal", Map.of(), null, null, null);
    ZoneState draw = state.zone("drawPile");
    ZoneState hand = state.zone("hand_Alice");
    int handBefore = hand.size();
    boolean applied =
        newExecutor(state).checkAndHandleDrawPenalty(ts, "drawPile", "hand_Alice", false);
    assertTrue(applied);
    assertEquals(0, state.getVariable("penal"));
    assertEquals(handBefore + 2, hand.size());
    assertEquals(5, draw.size());
  }

  @Test
  void executeDealerPhase_revealAll_flipsDealerCards() {
    GameState state = stateWithDrawPileAndHand();
    ZoneState dealer = state.zone("dealerH");
    newExecutor(state)
        .executeDealerPhase(new TurnStructure.DealerPhase(true, null, "drawPile", "dealerH"));
    assertTrue(dealer.cards().stream().allMatch(CardInstance::isFaceUp));
  }

  private static TurnStructure turnWithOnlyPass() {
    return new TurnStructure(
        "roundRobin", null, null, null, Map.of("p", new TurnStructure.TurnAction(
            null, null, null, false, false, true)), null, null, null);
  }

  private static GameState stateWithDrawPileAndHand() {
    Map<String, CardTemplate> cardTypes = Map.of(
        "c", new CardTemplate("c", "c", "H", "1", "b", List.of(1), List.of(), "", ""));
    Map<String, ZoneDefinition> zones = new LinkedHashMap<>();
    zones.put("table", new ZoneDefinition("table", null, Map.of(), "stack", false));
    zones.put("drawPile", new ZoneDefinition("drawPile", null, Map.of(), "stack", false));
    zones.put("hand", new ZoneDefinition("hand", null, Map.of(), "list", true));
    zones.put("dealerH", new ZoneDefinition("dealerH", null, Map.of(), "stack", false));
    GameDefinition def =
        new GameDefinition(
            cardTypes,
            Map.of(),
            zones,
            Map.of(),
            new PlayerDefinition(null, "P", "human", 0),
            Map.of(),
            List.of(),
            Map.of());
    GameState state = new GameState(def, List.of("Alice"), new Random(0));
    ZoneState draw = state.zone("drawPile");
    for (int i = 0; i < 7; i++) {
      draw.addToTop(state.createCardInstance("c", true));
    }
    state.zone("dealerH").addToTop(state.createCardInstance("c", false));
    return state;
  }

  private static Map<String, ZoneDefinition> onlyTableZone() {
    return Map.of("table", new ZoneDefinition("table", null, Map.of(), "stack", false));
  }

  private static GameState emptyState() {
    return new GameState(
        new GameDefinition(
            Map.of(),
            Map.of(),
            Map.of("t", new ZoneDefinition("t", null, Map.of(), "stack", false)),
            Map.of(),
            new PlayerDefinition(null, "Player", "human", 25),
            Map.of(),
            List.of(),
            Map.of()),
        List.of("Alice"),
        new Random(0));
  }

  private static TurnStructureExecutor newExecutor(GameState state) {
    ExpressionEvaluator ev = new ExpressionEvaluator(state);
    return new TurnStructureExecutor(state, ev, new ActionExecutor(state, ev));
  }
}
