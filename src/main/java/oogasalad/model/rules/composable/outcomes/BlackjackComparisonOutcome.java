package oogasalad.model.rules.composable.outcomes;

import java.util.List;
import oogasalad.model.rules.blackjack.BlackjackPayoutPolicy;
import oogasalad.model.rules.composable.OutcomeModel;

/**
 * Outcome model for blackjack comparison rounds.
 *
 * @param playerSettlements per-player settlement contexts
 */
public record BlackjackComparisonOutcome(
    List<PlayerSettlement> playerSettlements) implements OutcomeModel {

  /**
   * Per-player settlement payload.
   *
   * @param playerId seat id
   * @param context payout context
   */
  public record PlayerSettlement(
      String playerId, BlackjackPayoutPolicy.SettlementContext context) {}
}

