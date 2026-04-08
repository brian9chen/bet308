package oogasalad.model.rules.composable;

import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.ValidationResult;

/**
 * Default shared wager validation and chip transfer logic.
 *
 * @author Allen Yao
 */
public final class StandardBettingComponent implements BettingComponent {

  @Override
  public ValidationResult validateWager(
      GameAction action,
      GameTable state,
      int minAmount,
      int maxAmount,
      boolean includeExistingBetInAvailable) {
    int amount = action.amount().orElse(0);
    if (amount < minAmount || amount > maxAmount) {
      return ValidationResult.invalid("Bet outside configured limits");
    }
    int available = state.balance(action.playerId());
    if (includeExistingBetInAvailable) {
      available += state.bet(action.playerId());
    }
    if (amount > available) {
      return ValidationResult.invalid("Insufficient balance");
    }
    return ValidationResult.ok();
  }

  @Override
  public void applyWager(GameAction action, GameTable state, boolean replaceExistingBet) {
    int amount = action.amount().orElse(0);
    if (amount <= 0) {
      return;
    }
    String playerId = action.playerId();
    if (replaceExistingBet) {
      int previous = state.bet(playerId);
      if (previous > 0) {
        state.addBalance(playerId, previous);
      }
      state.addBalance(playerId, -amount);
      state.setBet(playerId, amount);
      return;
    }
    state.addBalance(playerId, -amount);
    state.setBet(playerId, state.bet(playerId) + amount);
  }
}
