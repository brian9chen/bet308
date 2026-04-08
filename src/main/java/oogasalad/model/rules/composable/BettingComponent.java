package oogasalad.model.rules.composable;

import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.ValidationResult;

/**
 * Shared betting behavior used across game presets.
 *
 * @author Allen Yao
 */
public interface BettingComponent {

  ValidationResult validateWager(
      GameAction action,
      GameTable state,
      int minAmount,
      int maxAmount,
      boolean includeExistingBetInAvailable);

  void applyWager(GameAction action, GameTable state, boolean replaceExistingBet);
}
