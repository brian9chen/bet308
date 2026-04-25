package oogasalad.model.interpreter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Random;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.ZoneState;
import org.junit.jupiter.api.Test;

class ExpressionEvaluatorTest {

  @Test
  void evaluateNumber_arithmeticAndParamsAndMaps() {
    GameState state = minimalState();
    state.setParam("bustThreshold", 21);
    state.setVariable("x", Map.of("y", 5));
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);

    assertEquals(0.0, evaluator.evaluateNumber("1 + 2 - 3"), 1e-9);
    assertEquals(6.0, evaluator.evaluateNumber("x.y + 1"), 1e-9);
    assertEquals(21.0, evaluator.evaluateNumber("params.bustThreshold"), 1e-9);
  }

  @Test
  void interpolate_replacesVariablesAndUnknownBecomesNullString() {
    GameState state = minimalState();
    state.setVariable("name", "Ada");
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);

    assertEquals("Hello Ada", evaluator.interpolate("Hello $name"));
    assertEquals("Value null", evaluator.interpolate("Value $doesNotExist"));
  }

  @Test
  void evaluate_builtinsOverZoneState() {
    GameState state = minimalState();
    state.setParam("bustThreshold", 21);
    ZoneState hand = state.zone("hand");
    hand.addToTop(new CardInstance("c1", "ace_spades", true));
    hand.addToTop(new CardInstance("c2", "nine_hearts", true));
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);

    assertEquals(20.0, evaluator.evaluateNumber("handTotal('hand')"), 1e-9);
    assertEquals(2.0, evaluator.evaluateNumber("count('hand')"), 1e-9);
    assertEquals("9", evaluator.evaluate("topCardProp('hand', 'rank')"));
  }

  @Test
  void evaluate_rangeProducesList() {
    GameState state = minimalState();
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);

    Object result = evaluator.evaluate("range(4)");
    List<?> list = assertInstanceOf(List.class, result);
    assertEquals(List.of(0, 1, 2, 3), list);
  }

  @Test
  void evaluate_topCardPropOnEmptyZone_returnsNull() {
    GameState state = minimalState();
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);

    assertNull(evaluator.evaluate("topCardProp('hand', 'rank')"));
  }

  @Test
  void evaluateBoolean_coercesNumbersAndNulls() {
    GameState state = minimalState();
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);

    assertTrue(evaluator.evaluateBoolean("1"));
    assertTrue(evaluator.evaluateBoolean("'hi'"));
    assertEquals(false, evaluator.evaluateBoolean("0"));
    assertEquals(false, evaluator.evaluateBoolean("missingVar"));
  }

  @Test
  void evaluateNumber_whenNotANumber_throws() {
    GameState state = minimalState();
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);

    assertThrows(RuntimeException.class, () -> evaluator.evaluateNumber("'not a number'"));
    assertThrows(RuntimeException.class, () -> evaluator.evaluate("unknownFn(1)"));
  }

  private static GameState minimalState() {
    Map<String, CardTemplate> cards =
        Map.of(
            "ace_spades",
            new CardTemplate("ace_spades", "Ace", "spades", "A", "black", List.of(1, 11), List.of(),
                null, null),
            "nine_hearts",
            new CardTemplate("nine_hearts", "Nine", "hearts", "9", "red", List.of(9), List.of(),
                null, null));

    Map<String, ZoneDefinition> zones =
        Map.of("hand", new ZoneDefinition("hand", null, Map.of(), "list", false));

    PlayerDefinition template = new PlayerDefinition(null, "Player", "human", 100);
    GameDefinition def =
        new GameDefinition(cards, Map.of(), zones, Map.of(), template, Map.of(), List.of(), Map.of());

    return new GameState(def, List.of("P1", "P2"), new Random(1));
  }
}

