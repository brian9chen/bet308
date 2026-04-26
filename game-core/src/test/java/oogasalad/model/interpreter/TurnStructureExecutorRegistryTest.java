package oogasalad.model.interpreter;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import oogasalad.model.authoring.AiStrategy;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.TurnStructure;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.runtime.GameState;
import org.junit.jupiter.api.Test;

/**
 * Verifies registry-backed turn AI and win-condition dispatch.
 *
 * @author Allen Yao
 */
class TurnStructureExecutorRegistryTest {

  @Test
  void executeAiTurn_ThresholdHitStrategy_ChoosesHitBelowThreshold() {
    GameState state = newState();
    seedHand(state, "five");
    seedZone(state, "drawPile", "nine");
    TurnStructure ts = turnStructure(Map.of(
        "hit", new TurnStructure.TurnAction(
            new TurnStructure.DrawSpec("drawPile", "1", "up"), null, null, false, false, true),
        "stand", new TurnStructure.TurnAction(null, null, null, false, false, true)), null);
    TurnStructureExecutor executor = newExecutor(state);

    String chosen = executor.executeAiTurn(
        ts, new AiStrategy("thresholdHit", Map.of("standAt", 17)), "Alice");

    assertEquals("hit", chosen);
    assertEquals(2, state.zone("hand_Alice").size());
  }

  @Test
  void executeAiTurn_PriorityMatchStrategy_PlaysMatchingColorCard() {
    GameState state = newState();
    state.setVariable("currentColor", "Red");
    seedHand(state, "red_five");
    seedZone(state, "discardPile", "blue_nine");
    TurnStructure ts = turnStructure(Map.of(
        "playCard", new TurnStructure.TurnAction(
            null, "discardPile", null, false, false, true),
        "drawCard", new TurnStructure.TurnAction(
            new TurnStructure.DrawSpec("drawPile", "1", "up"), null, null, false, false, true)), null);
    TurnStructureExecutor executor = newExecutor(state);

    String chosen = executor.executeAiTurn(
        ts, new AiStrategy("priorityMatch", Map.of("discardPile", "discardPile")), "Alice");

    assertEquals("playCard", chosen);
    assertEquals(0, state.zone("hand_Alice").size());
    assertEquals(2, state.zone("discardPile").size());
  }

  @Test
  void executeAiTurn_HandScoreThresholdStrategy_ChoosesFoldBelowThreshold() {
    GameState state = newState();
    seedHand(state, "red_five");
    TurnStructure ts = turnStructure(Map.of(
        "fold", new TurnStructure.TurnAction(null, null, null, false, false, true),
        "call", new TurnStructure.TurnAction(null, null, null, false, false, true)), null);
    TurnStructureExecutor executor = newExecutor(state);

    String chosen = executor.executeAiTurn(
        ts, new AiStrategy("handScoreThreshold", Map.of("foldBelow", 1)), "Alice");

    assertEquals("fold", chosen);
  }

  @Test
  void executeAiTurn_UnknownStrategy_UsesDefaultEndingAction() {
    GameState state = newState();
    TurnStructure ts = turnStructure(Map.of(
        "first", new TurnStructure.TurnAction(null, null, null, false, false, false),
        "second", new TurnStructure.TurnAction(null, null, null, false, false, true)), null);
    TurnStructureExecutor executor = newExecutor(state);

    String chosen = executor.executeAiTurn(ts, new AiStrategy("unknown", Map.of()), "Alice");

    assertEquals("second", chosen);
  }

  @Test
  void executeTurnAction_EmptyHandWinCondition_SetsGameOverAndWinner() {
    GameState state = newState();
    TurnStructure ts = turnStructure(
        Map.of("done", new TurnStructure.TurnAction(null, null, null, false, false, true)),
        new TurnStructure.WinCondition("emptyHand", Map.of()));
    TurnStructureExecutor executor = newExecutor(state);

    executor.executeTurnAction(ts, "done", "Alice", Map.of());

    assertEquals(true, state.getVariable("gameOver"));
    assertEquals("Alice", state.getVariable("winnerPlayer"));
  }

  @Test
  void executeTurnAction_UnknownWinCondition_NoOps() {
    GameState state = newState();
    TurnStructure ts = turnStructure(
        Map.of("done", new TurnStructure.TurnAction(null, null, null, false, false, true)),
        new TurnStructure.WinCondition("unknown", Map.of()));
    TurnStructureExecutor executor = newExecutor(state);

    executor.executeTurnAction(ts, "done", "Alice", Map.of());

    assertEquals(null, state.getVariable("gameOver"));
    assertEquals(null, state.getVariable("winnerPlayer"));
  }

  private static TurnStructureExecutor newExecutor(GameState state) {
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);
    return new TurnStructureExecutor(state, evaluator, new ActionExecutor(state, evaluator));
  }

  private static TurnStructure turnStructure(
      Map<String, TurnStructure.TurnAction> actions,
      TurnStructure.WinCondition winCondition) {
    return new TurnStructure(
        "roundRobin", null, null, null, new LinkedHashMap<>(actions), winCondition, null, null);
  }

  private static GameState newState() {
    Map<String, CardTemplate> cards = Map.of(
        "five", card("five", "5", "Red", 5),
        "nine", card("nine", "9", "Blue", 9),
        "red_five", card("red_five", "5", "Red", 5),
        "blue_nine", card("blue_nine", "9", "Blue", 9));
    Map<String, ZoneDefinition> zones = new LinkedHashMap<>();
    zones.put("hand", new ZoneDefinition("hand", null, Map.of(), "list", true));
    zones.put("drawPile", new ZoneDefinition("drawPile", null, Map.of(), "stack", false));
    zones.put("discardPile", new ZoneDefinition("discardPile", null, Map.of(), "stack", false));
    GameDefinition def = new GameDefinition(
        cards,
        Map.of(),
        zones,
        Map.of(),
        new PlayerDefinition(null, "Player", "human", 100),
        new LinkedHashMap<>(),
        List.of(),
        Map.of());
    return new GameState(def, List.of("Alice"), new Random(0));
  }

  private static CardTemplate card(String id, String rank, String suit, int value) {
    return new CardTemplate(id, id, suit, rank, suit, List.of(value), List.of(), "", "");
  }

  private static void seedHand(GameState state, String cardTypeId) {
    seedZone(state, "hand_Alice", cardTypeId);
  }

  private static void seedZone(GameState state, String zoneId, String cardTypeId) {
    state.zone(zoneId).addToTop(state.createCardInstance(cardTypeId, true));
  }
}
