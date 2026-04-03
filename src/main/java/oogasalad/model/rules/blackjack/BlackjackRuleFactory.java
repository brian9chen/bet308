package oogasalad.model.rules.blackjack;

import java.util.Objects;
import oogasalad.model.config.BlackjackRuleConfig;
import oogasalad.model.data.Deck;
import oogasalad.model.rules.cards.StandardPlayingCards;
import oogasalad.model.rules.dealing.RoundRobinInitialDeal;

/**
 * Builds BlackjackRules from BlackjackRuleConfig by wiring a hand evaluator and concrete fields.
 *
 * @author Michael Lei
 * @author Brian Chen
 */
public final class BlackjackRuleFactory {

  private static final int DEFAULT_MIN_BET = 10;
  private static final int DEFAULT_MAX_BET = 500;
  private static final int DEFAULT_BUST_THRESHOLD = 21;
  private static final int DEFAULT_NATURAL_CARD_COUNT = 2;
  private static final int DEFAULT_DOUBLE_DOWN_HAND_SIZE = 2;
  private static final int DEFAULT_DOUBLE_DOWN_STAKE_MULTIPLIER = 2;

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

  /**
   * Builds rules with hardcoded defaults when no JSON config is available. Rank keys match
   * {@link StandardPlayingCards} so card IDs resolve to image assets correctly.
   *
   * @return blackjack rules with standard casino defaults
   */
  public static BlackjackRules createDefault() {
    HandTotalRules handTotalRules =
        HandTotalRules.builder()
            .put("Ace", 1, 11)
            .put("Jack", 10)
            .put("Queen", 10)
            .put("King", 10)
            .build();

    BlackjackRuleConfig config =
        new BlackjackRuleConfig(
            "blackjack",
            DEFAULT_MIN_BET,
            DEFAULT_MAX_BET,
            handTotalRules,
            () -> new Deck(StandardPlayingCards.singleDeckOrdered()),
            Deck::shuffle,
            new RoundRobinInitialDeal(2),
            (dealerHand, evaluator) -> evaluator.bestTotal(dealerHand) < 17,
            BlackjackRuleFactory::defaultPayoutCredit,
            DEFAULT_BUST_THRESHOLD,
            DEFAULT_NATURAL_CARD_COUNT,
            DEFAULT_DOUBLE_DOWN_HAND_SIZE,
            DEFAULT_DOUBLE_DOWN_STAKE_MULTIPLIER);
    return create(config);
  }

  /**
   * Standard blackjack payout: 2.5x on natural, 2x on win, 1x push, 0 on loss/bust.
   */
  static int defaultPayoutCredit(BlackjackPayoutPolicy.SettlementContext context) {
    int bet = context.betChips();
    if (context.playerBust()) {
      return 0;
    }
    if (context.playerNatural() && !context.dealerNatural()) {
      return bet * 5 / 2;
    }
    boolean dealerBust = context.dealerTotal() > context.bustThreshold();
    if (dealerBust || context.playerTotal() > context.dealerTotal()) {
      return bet * 2;
    }
    if (context.playerTotal() == context.dealerTotal()) {
      return bet;
    }
    return 0;
  }
}
