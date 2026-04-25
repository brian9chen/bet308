package oogasalad.model.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Exercises default methods on {@link GameContext}.
 *
 * @author Brian Chen
 */
class GameContextDefaultMethodsTest {

  @Test
  void actionHistoryActorLabel_DefaultYouNullAndSeats_ExpectedLabels() {
    GameContext ctx = minimalContext();
    assertEquals("Unknown", ctx.actionHistoryActorLabel(null));
    assertEquals("Human player", ctx.actionHistoryActorLabel("You"));
    assertEquals("Human player", ctx.actionHistoryActorLabel("  you  "));
    assertEquals("seat2", ctx.actionHistoryActorLabel("seat2"));
  }

  private static GameContext minimalContext() {
    return new GameContext() {
      @Override
      public String gameType() {
        return "t";
      }

      @Override
      public String activePlayerId() {
        return "a";
      }

      @Override
      public String currentPhase() {
        return "p";
      }

      @Override
      public List<String> allPlayerIds() {
        return List.of();
      }

      @Override
      public Map<String, Integer> playerBalances() {
        return Map.of();
      }

      @Override
      public String toPromptFragment() {
        return "";
      }
    };
  }
}
