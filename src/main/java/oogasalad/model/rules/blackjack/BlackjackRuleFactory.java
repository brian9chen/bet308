package oogasalad.model.rules.blackjack;

import java.util.Objects;
import oogasalad.model.config.BlackjackRuleConfig;

/**
 * Builds BlackjackRules from BlackjackRuleConfig by wiring a hand evaluator and concrete fields.
 *
 * @author Michael Lei
 */
public final class BlackjackRuleFactory {

  private BlackjackRuleFactory() {}

  /**
   * @param config authoring config
   * @return configured rules
   */
  public static BlackjackRules create(BlackjackRuleConfig config) {
    Objects.requireNonNull(config, "config");
    BlackjackHandEvaluator handEvaluator =
        new BlackjackHandEvaluator(
            config.bustThreshold(),
            config.handTotalRules(),
            config.naturalHandCardCount());
    return new BlackjackRules(
        config.gameId(),
        config.tableMinBet(),
        config.tableMaxBet(),
        handEvaluator,
        config.deckFactory(),
        config.shuffleStrategy(),
        config.initialDealStrategy(),
        config.dealerDrawPolicy(),
        config.payoutPolicy(),
        config.doubleDownHandSize(),
        config.doubleDownStakeMultiplier());
  }
}
