package oogasalad.model.interpreter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Random;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.runtime.GameState;
import org.junit.jupiter.api.Test;

class CardFilterEvaluatorTest {

  @Test
  void matches_trueWhenExpressionMatchesCardTemplateFields() {
    GameState state = minimalState();
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);
    CardTemplate nineHearts =
        new CardTemplate("nine_hearts", "Nine", "hearts", "9", "red", List.of(9), List.of(), null, null);

    assertTrue(
        CardFilterEvaluator.matches(state, evaluator, nineHearts, "_cardSuit == 'hearts'"));
    assertTrue(CardFilterEvaluator.matches(state, evaluator, nineHearts, "_cardRank == '9'"));
    assertTrue(CardFilterEvaluator.matches(state, evaluator, nineHearts, "_cardColor == 'red'"));
  }

  @Test
  void matches_falseWhenExpressionDoesNotMatch() {
    GameState state = minimalState();
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);
    CardTemplate nineHearts =
        new CardTemplate("nine_hearts", "Nine", "hearts", "9", "red", List.of(9), List.of(), null, null);

    assertFalse(
        CardFilterEvaluator.matches(state, evaluator, nineHearts, "_cardSuit == 'spades'"));
  }

  @Test
  void matches_restoresPriorCardContextVariables() {
    GameState state = minimalState();
    state.setVariable("_cardSuit", "oldSuit");
    state.setVariable("_cardRank", "oldRank");
    state.setVariable("_cardColor", "oldColor");
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);
    CardTemplate aceSpades =
        new CardTemplate(
            "ace_spades", "Ace", "spades", "A", "black", List.of(1, 11), List.of(), null, null);

    assertTrue(CardFilterEvaluator.matches(state, evaluator, aceSpades, "_cardSuit == 'spades'"));

    assertEquals("oldSuit", state.getVariable("_cardSuit"));
    assertEquals("oldRank", state.getVariable("_cardRank"));
    assertEquals("oldColor", state.getVariable("_cardColor"));
  }

  @Test
  void matches_restoresNullBindingsAfterEvaluation() {
    GameState state = minimalState();
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);
    CardTemplate aceSpades =
        new CardTemplate(
            "ace_spades", "Ace", "spades", "A", "black", List.of(1, 11), List.of(), null, null);

    assertNull(state.getVariable("_cardSuit"));
    assertTrue(CardFilterEvaluator.matches(state, evaluator, aceSpades, "_cardSuit == 'spades'"));
    assertNull(state.getVariable("_cardSuit"));
    assertNull(state.getVariable("_cardRank"));
    assertNull(state.getVariable("_cardColor"));
  }

  @Test
  void matches_evaluatorThrows_stillRestoresVariables() {
    GameState state = minimalState();
    state.setVariable("_cardSuit", "restored");
    state.setVariable("_cardRank", "R");
    state.setVariable("_cardColor", "C");
    ExpressionEvaluator evaluator = mock(ExpressionEvaluator.class);
    when(evaluator.evaluateBoolean(anyString())).thenThrow(new RuntimeException("eval failed"));
    CardTemplate any =
        new CardTemplate("t", "T", "diamonds", "2", "red", List.of(2), List.of(), null, null);

    assertThrows(
        RuntimeException.class,
        () -> CardFilterEvaluator.matches(state, evaluator, any, "true"));

    assertEquals("restored", state.getVariable("_cardSuit"));
    assertEquals("R", state.getVariable("_cardRank"));
    assertEquals("C", state.getVariable("_cardColor"));
  }

  private static GameState minimalState() {
    Map<String, CardTemplate> cards =
        Map.of(
            "ace_spades",
            new CardTemplate(
                "ace_spades", "Ace", "spades", "A", "black", List.of(1, 11), List.of(), null, null),
            "nine_hearts",
            new CardTemplate(
                "nine_hearts", "Nine", "hearts", "9", "red", List.of(9), List.of(), null, null));
    Map<String, ZoneDefinition> zones =
        Map.of("hand", new ZoneDefinition("hand", null, Map.of(), "list", false));
    PlayerDefinition template = new PlayerDefinition(null, "Player", "human", 100);
    GameDefinition def =
        new GameDefinition(cards, Map.of(), zones, Map.of(), template, Map.of(), List.of(), Map.of());
    return new GameState(def, List.of("P1", "P2"), new Random(1));
  }
}
