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

  @Test
  void aceToFiveLowHand_wheelBeatsSixLow_evenWhenSuited() {
    GameState state = lowballState(Map.of(
        "wheelFlush", List.of(
            "ace_spades", "two_spades", "three_spades", "four_spades", "five_spades"),
        "sixLow", List.of(
            "ace_hearts", "two_clubs", "three_diamonds", "four_hearts", "six_clubs")));
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);

    double wheelScore = evaluator.evaluateNumber("aceToFiveLowHand('wheelFlush')");
    double sixLowScore = evaluator.evaluateNumber("aceToFiveLowHand('sixLow')");

    assertTrue(
        wheelScore < sixLowScore,
        "A-2-3-4-5 should be the best low even when it is a straight flush");
  }

  @Test
  void aceToFiveLowHand_ignoresFlushesWhenRanksMatch() {
    GameState state = lowballState(Map.of(
        "wheelFlush", List.of(
            "ace_spades", "two_spades", "three_spades", "four_spades", "five_spades"),
        "wheelRainbow", List.of(
            "ace_hearts", "two_clubs", "three_diamonds", "four_spades", "five_hearts")));
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);

    double flushScore = evaluator.evaluateNumber("aceToFiveLowHand('wheelFlush')");
    double rainbowScore = evaluator.evaluateNumber("aceToFiveLowHand('wheelRainbow')");

    assertEquals(
        flushScore,
        rainbowScore,
        1e-9,
        "Flushes should not change the ace-to-five lowball ranking");
  }

  @Test
  void aceToFiveLowHand_unpairedHandBeatsPair() {
    GameState state = lowballState(Map.of(
        "sevenLow", List.of(
            "ace_clubs", "two_diamonds", "four_spades", "five_hearts", "seven_clubs"),
        "pairLow", List.of(
            "ace_diamonds", "two_hearts", "three_clubs", "four_diamonds", "four_clubs")));
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);

    double sevenLowScore = evaluator.evaluateNumber("aceToFiveLowHand('sevenLow')");
    double pairLowScore = evaluator.evaluateNumber("aceToFiveLowHand('pairLow')");

    assertTrue(
        sevenLowScore < pairLowScore,
        "Any unpaired hand should beat a one-pair hand in ace-to-five lowball");
  }

  @Test
  void aceToFiveLowHand_breaksTiesByNextHighestCard() {
    GameState state = lowballState(Map.of(
        "sixFourLow", List.of(
            "ace_clubs", "two_spades", "three_diamonds", "four_clubs", "six_hearts"),
        "sixFiveLow", List.of(
            "ace_hearts", "two_clubs", "three_hearts", "five_diamonds", "six_spades")));
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);

    double sixFourLowScore = evaluator.evaluateNumber("aceToFiveLowHand('sixFourLow')");
    double sixFiveLowScore = evaluator.evaluateNumber("aceToFiveLowHand('sixFiveLow')");

    assertTrue(
        sixFourLowScore < sixFiveLowScore,
        "When the highest card ties, the next highest card should decide the better low");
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

  private static GameState lowballState(Map<String, List<String>> zoneCards) {
    Map<String, CardTemplate> cards = lowballCards();
    Map<String, ZoneDefinition> zones = new HashMap<>();
    for (String zoneId : zoneCards.keySet()) {
      zones.put(zoneId, new ZoneDefinition(zoneId, null, Map.of(), "list", false));
    }

    PlayerDefinition template = new PlayerDefinition(null, "Player", "human", 100);
    GameDefinition def = new GameDefinition(cards, Map.of(), zones, Map.of(), template,
        Map.of(), List.of(), Map.of());
    GameState state = new GameState(def, List.of("P1"), new Random(1));

    for (Map.Entry<String, List<String>> entry : zoneCards.entrySet()) {
      List<String> handCards = entry.getValue();
      for (int i = 0; i < handCards.size(); i++) {
        state.zone(entry.getKey()).addToTop(
            new CardInstance(entry.getKey() + "_" + i, handCards.get(i), true));
      }
    }

    return state;
  }

  private static Map<String, CardTemplate> lowballCards() {
    Map<String, CardTemplate> cards = new HashMap<>();
    registerLowballCard(cards, "ace_spades", "Ace of Spades", "spades", "Ace", 1, "black");
    registerLowballCard(cards, "ace_hearts", "Ace of Hearts", "hearts", "Ace", 1, "red");
    registerLowballCard(cards, "ace_clubs", "Ace of Clubs", "clubs", "Ace", 1, "black");
    registerLowballCard(cards, "ace_diamonds", "Ace of Diamonds", "diamonds", "Ace", 1, "red");
    registerLowballCard(cards, "two_spades", "Two of Spades", "spades", "2", 2, "black");
    registerLowballCard(cards, "two_hearts", "Two of Hearts", "hearts", "2", 2, "red");
    registerLowballCard(cards, "two_clubs", "Two of Clubs", "clubs", "2", 2, "black");
    registerLowballCard(cards, "two_diamonds", "Two of Diamonds", "diamonds", "2", 2, "red");
    registerLowballCard(cards, "three_spades", "Three of Spades", "spades", "3", 3, "black");
    registerLowballCard(cards, "three_hearts", "Three of Hearts", "hearts", "3", 3, "red");
    registerLowballCard(cards, "three_clubs", "Three of Clubs", "clubs", "3", 3, "black");
    registerLowballCard(cards, "three_diamonds", "Three of Diamonds", "diamonds", "3", 3, "red");
    registerLowballCard(cards, "four_spades", "Four of Spades", "spades", "4", 4, "black");
    registerLowballCard(cards, "four_hearts", "Four of Hearts", "hearts", "4", 4, "red");
    registerLowballCard(cards, "four_clubs", "Four of Clubs", "clubs", "4", 4, "black");
    registerLowballCard(cards, "four_diamonds", "Four of Diamonds", "diamonds", "4", 4, "red");
    registerLowballCard(cards, "five_spades", "Five of Spades", "spades", "5", 5, "black");
    registerLowballCard(cards, "five_hearts", "Five of Hearts", "hearts", "5", 5, "red");
    registerLowballCard(cards, "five_diamonds", "Five of Diamonds", "diamonds", "5", 5, "red");
    registerLowballCard(cards, "six_spades", "Six of Spades", "spades", "6", 6, "black");
    registerLowballCard(cards, "six_hearts", "Six of Hearts", "hearts", "6", 6, "red");
    registerLowballCard(cards, "six_clubs", "Six of Clubs", "clubs", "6", 6, "black");
    registerLowballCard(cards, "seven_clubs", "Seven of Clubs", "clubs", "7", 7, "black");
    return cards;
  }

  private static void registerLowballCard(
      Map<String, CardTemplate> cards,
      String id,
      String name,
      String suit,
      String rank,
      int value,
      String color) {
    cards.put(id, new CardTemplate(id, name, suit, rank, color, List.of(value), List.of(),
        null, null));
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
