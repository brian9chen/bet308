package oogasalad.model.rules.composable.components;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import oogasalad.model.data.Hand;
import oogasalad.model.rules.GameTable;
import oogasalad.model.rules.blackjack.BlackjackHandEvaluator;
import oogasalad.model.rules.blackjack.BlackjackPayoutPolicy;
import oogasalad.model.rules.composable.OutcomeModel;
import oogasalad.model.rules.composable.WinCondition;
import oogasalad.model.rules.composable.outcomes.BlackjackComparisonOutcome;

/**
 * Blackjack-style player-vs-dealer total comparison win condition.
 */
public final class DealerTotalComparisonWinCondition implements WinCondition {

  private final BlackjackHandEvaluator handEvaluator;

  public DealerTotalComparisonWinCondition(BlackjackHandEvaluator handEvaluator) {
    this.handEvaluator = Objects.requireNonNull(handEvaluator, "handEvaluator");
  }

  @Override
  public OutcomeModel evaluate(GameTable state) {
    Hand dealer = state.dealerHand();
    boolean dealerNatural = handEvaluator.isNaturalBlackjack(dealer);
    int dealerTotal = handEvaluator.bestTotal(dealer);
    List<BlackjackComparisonOutcome.PlayerSettlement> players = new ArrayList<>();
    for (String seat : state.seatOrder()) {
      Hand hand = state.playerHand(seat);
      BlackjackPayoutPolicy.SettlementContext context =
          new BlackjackPayoutPolicy.SettlementContext(
              state.bet(seat),
              handEvaluator.isNaturalBlackjack(hand),
              dealerNatural,
              handEvaluator.isBust(hand),
              handEvaluator.bestTotal(hand),
              dealerTotal,
              handEvaluator.bustThreshold());
      players.add(new BlackjackComparisonOutcome.PlayerSettlement(seat, context));
    }
    return new BlackjackComparisonOutcome(players);
  }
}

