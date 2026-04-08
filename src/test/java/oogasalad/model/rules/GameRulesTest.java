package oogasalad.model.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Placeholder tests for shared rules API.
 *
 * @author Michael Lei
 */
class GameRulesTest {

  @Test
  void defaults_availableActionsAndMinCardsForDeal_areEmptyAndZero() {
    GameRules defaults = new MinimalRules();
    assertEquals(List.of(), defaults.availableActions("P1", null));
    assertEquals(0, defaults.minCardsForDeal(null));
  }

  private static final class MinimalRules implements GameRules {
    @Override
    public String gameId() {
      return "minimal";
    }

    @Override
    public void setupTable(GameTable state, Random random) {}

    @Override
    public ValidationResult validateAction(GameAction action, GameTable state) {
      return ValidationResult.ok();
    }

    @Override
    public void applyAction(GameAction action, GameTable state) {}

    @Override
    public void resolveRound(GameTable state) {}
  }
}
