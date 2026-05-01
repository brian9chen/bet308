package oogasalad.model.ai.poker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Constructor;
import java.util.List;
import java.util.Map;
import oogasalad.model.ai.AIDecisionEngine;
import oogasalad.model.ai.AIDecisionResult;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;
import org.junit.jupiter.api.Test;

class AceToFiveLowballEngineTest {

  @Test
  void decideAction_pairedHighHandWithFoldAvailable_prefersFold() throws Exception {
    AIDecisionEngine engine = newEngine();

    AIDecisionResult result = engine.decideAction(
        lowballContext(List.of(
            "King of Hearts", "King of Clubs", "7 of Diamonds", "4 of Spades", "2 of Hearts")),
        new HandActionLog(),
        List.of("fold", "call", "raise"));

    assertEquals("fold", result.action());
  }

  @Test
  void decideAction_smoothEightLowWithCallAvailable_prefersCall() throws Exception {
    AIDecisionEngine engine = newEngine();

    AIDecisionResult result = engine.decideAction(
        lowballContext(List.of(
            "Ace of Hearts", "2 of Clubs", "4 of Diamonds", "6 of Spades", "8 of Hearts")),
        new HandActionLog(),
        List.of("fold", "call"));

    assertEquals("call", result.action());
  }

  @Test
  void decideAction_checkAvailableWithoutCall_prefersCheck() throws Exception {
    AIDecisionEngine engine = newEngine();

    AIDecisionResult result = engine.decideAction(
        lowballContext(List.of(
            "King of Hearts", "King of Clubs", "7 of Diamonds", "4 of Spades", "2 of Hearts")),
        new HandActionLog(),
        List.of("check", "raise"));

    assertEquals("check", result.action());
  }

  @Test
  void decideAction_emptyLegalActions_throwsIllegalArgument() throws Exception {
    AIDecisionEngine engine = newEngine();

    assertThrows(
        IllegalArgumentException.class,
        () -> engine.decideAction(lowballContext(List.of("Ace of Hearts")), new HandActionLog(), List.of()));
  }

  private static AIDecisionEngine newEngine() throws Exception {
    Class<?> clazz = Class.forName("oogasalad.model.ai.poker.AceToFiveLowballEngine");
    Constructor<?> ctor = clazz.getDeclaredConstructor();
    return (AIDecisionEngine) ctor.newInstance();
  }

  private static GameContext lowballContext(List<String> holeCards) {
    return new GameContext() {
      @Override
      public String gameType() {
        return "ace_to_five_lowball";
      }

      @Override
      public String activePlayerId() {
        return "bot1";
      }

      @Override
      public String currentPhase() {
        return "betting";
      }

      @Override
      public List<String> allPlayerIds() {
        return List.of("You", "bot1");
      }

      @Override
      public Map<String, Integer> playerBalances() {
        return Map.of("You", 900, "bot1", 800);
      }

      @Override
      public String toPromptFragment() {
        return "Hole cards: " + holeCards;
      }
    };
  }
}
