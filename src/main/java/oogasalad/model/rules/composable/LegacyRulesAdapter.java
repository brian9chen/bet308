package oogasalad.model.rules.composable;

import java.util.Random;
import oogasalad.model.rules.GameRules;
import oogasalad.model.rules.GameTable;

/**
 * Adapter helpers to compose existing GameRules implementations.
 *
 * @author Allen Yao
 */
public final class LegacyRulesAdapter {

  private LegacyRulesAdapter() {}

  public static DealPolicy dealPolicy(GameRules rules) {
    return new DealPolicy() {
      @Override
      public void setupTable(GameTable state, Random random) {
        rules.setupTable(state, random);
      }

      @Override
      public int minCardsForDeal(GameTable state) {
        return rules.minCardsForDeal(state);
      }
    };
  }

  public static ActionCapability actionCapability(GameRules rules) {
    return new ActionCapability() {
      @Override
      public oogasalad.model.rules.ValidationResult validateAction(
          oogasalad.model.rules.GameAction action, GameTable state) {
        return rules.validateAction(action, state);
      }

      @Override
      public void applyAction(oogasalad.model.rules.GameAction action, GameTable state) {
        rules.applyAction(action, state);
      }

      @Override
      public java.util.List<oogasalad.model.rules.ActionType> availableActions(
          String playerId, GameTable state) {
        return rules.availableActions(playerId, state);
      }
    };
  }
}
