package oogasalad.model.interpreter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.constants.PokerHandEncoding;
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

  @Test
  void bestOmahaHand_enforcesExactlyTwoHoleCards() {
    // Hole: 2c 3d 4h 5s  —  Community: As Ah Ac Ad 6c
    // Hold'em (unrestricted): best 5 from 9 = Four Aces + 6  → TIER_FOUR_KIND
    // Omaha (exactly 2 hole + 3 community): best = {4,5} + {A,A,A} = Three Aces → TIER_THREE_KIND
    GameState state = omahaState();
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);

    double score = evaluator.evaluateNumber("bestOmahaHand('hole', 'community')");

    assertTrue(score >= PokerHandEncoding.TIER_THREE_KIND * PokerHandEncoding.HAND_CATEGORY_MULTIPLIER,
        "Expected at least Three of a Kind");
    assertTrue(score < PokerHandEncoding.TIER_FOUR_KIND * PokerHandEncoding.HAND_CATEGORY_MULTIPLIER,
        "PLO constraint violated: must use exactly 2 hole cards, so Four of a Kind Aces is impossible");
  }

  private static GameState omahaState() {
    Map<String, CardTemplate> cards = new HashMap<>();
    cards.put("two_clubs",      new CardTemplate("two_clubs",      "Two",   "clubs",    "2",   "black", List.of(2),  List.of(), null, null));
    cards.put("three_diamonds", new CardTemplate("three_diamonds", "Three", "diamonds", "3",   "red",   List.of(3),  List.of(), null, null));
    cards.put("four_hearts",    new CardTemplate("four_hearts",    "Four",  "hearts",   "4",   "red",   List.of(4),  List.of(), null, null));
    cards.put("five_spades",    new CardTemplate("five_spades",    "Five",  "spades",   "5",   "black", List.of(5),  List.of(), null, null));
    cards.put("ace_spades",     new CardTemplate("ace_spades",     "Ace",   "spades",   "Ace", "black", List.of(14), List.of(), null, null));
    cards.put("ace_hearts",     new CardTemplate("ace_hearts",     "Ace",   "hearts",   "Ace", "red",   List.of(14), List.of(), null, null));
    cards.put("ace_clubs",      new CardTemplate("ace_clubs",      "Ace",   "clubs",    "Ace", "black", List.of(14), List.of(), null, null));
    cards.put("ace_diamonds",   new CardTemplate("ace_diamonds",   "Ace",   "diamonds", "Ace", "red",   List.of(14), List.of(), null, null));
    cards.put("six_clubs",      new CardTemplate("six_clubs",      "Six",   "clubs",    "6",   "black", List.of(6),  List.of(), null, null));

    Map<String, ZoneDefinition> zones = Map.of(
        "hole",      new ZoneDefinition("hole",      null, Map.of(), "list", false),
        "community", new ZoneDefinition("community", null, Map.of(), "list", false));

    PlayerDefinition template = new PlayerDefinition(null, "Player", "human", 100);
    GameDefinition def = new GameDefinition(cards, Map.of(), zones, Map.of(), template,
        Map.of(), List.of(), Map.of());
    GameState state = new GameState(def, List.of("P1"), new Random(1));

    state.zone("hole").addToTop(new CardInstance("h1", "two_clubs",      true));
    state.zone("hole").addToTop(new CardInstance("h2", "three_diamonds", true));
    state.zone("hole").addToTop(new CardInstance("h3", "four_hearts",    true));
    state.zone("hole").addToTop(new CardInstance("h4", "five_spades",    true));

    state.zone("community").addToTop(new CardInstance("c1", "ace_spades",   true));
    state.zone("community").addToTop(new CardInstance("c2", "ace_hearts",   true));
    state.zone("community").addToTop(new CardInstance("c3", "ace_clubs",    true));
    state.zone("community").addToTop(new CardInstance("c4", "ace_diamonds", true));
    state.zone("community").addToTop(new CardInstance("c5", "six_clubs",    true));

    return state;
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

