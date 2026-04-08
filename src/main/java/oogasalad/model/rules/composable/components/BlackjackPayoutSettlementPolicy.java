package oogasalad.model.rules.composable.components;

import java.util.Objects;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.RoundResult;
import oogasalad.model.rules.blackjack.BlackjackPayoutPolicy;
import oogasalad.model.rules.composable.OutcomeModel;
import oogasalad.model.rules.composable.SettlementPolicy;
import oogasalad.model.rules.composable.outcomes.BlackjackComparisonOutcome;

/**
 * Settlement policy for blackjack payout outcomes.
 */
public final class BlackjackPayoutSettlementPolicy implements SettlementPolicy {

  private final BlackjackPayoutPolicy payoutPolicy;

  public BlackjackPayoutSettlementPolicy(BlackjackPayoutPolicy payoutPolicy) {
    this.payoutPolicy = Objects.requireNonNull(payoutPolicy, "payoutPolicy");
  }

  @Override
  public void settle(GameTable state, OutcomeModel outcome) {
    if (!(outcome instanceof BlackjackComparisonOutcome blackjackOutcome)) {
      throw new IllegalArgumentException("Expected BlackjackComparisonOutcome");
    }
    state.clearRoundResults();
    for (BlackjackComparisonOutcome.PlayerSettlement player : blackjackOutcome.playerSettlements()) {
      int credit = payoutPolicy.creditAfterSettlement(player.context());
      state.addBalance(player.playerId(), credit);
      state.setRoundResult(player.playerId(), classifyOutcome(player.context(), credit));
      state.setBet(player.playerId(), 0);
    }
  }

  private RoundResult classifyOutcome(BlackjackPayoutPolicy.SettlementContext context, int credit) {
    int net = credit - context.betChips();
    if (context.playerBust()) {
      return new RoundResult(RoundResult.BUST, net);
    }
    if (context.playerNatural() && !context.dealerNatural()) {
      return new RoundResult(RoundResult.BLACKJACK, net);
    }
    if (credit > context.betChips()) {
      return new RoundResult(RoundResult.WIN, net);
    }
    if (credit == context.betChips()) {
      return new RoundResult(RoundResult.PUSH, net);
    }
    return new RoundResult(RoundResult.LOSE, net);
  }
}

