package oogasalad.model.config;

import java.util.Objects;
import oogasalad.model.rules.dealing.InitialDealStrategy;
import oogasalad.model.rules.blackjack.BlackjackPayoutPolicy;
import oogasalad.model.rules.blackjack.DealerDrawPolicy;
import oogasalad.model.rules.blackjack.DeckFactory;
import oogasalad.model.rules.blackjack.HandTotalRules;
import oogasalad.model.rules.blackjack.ShuffleStrategy;

/**
 * Fully explicit blackjack parameters. Authoring supplies every policy and strategy; the model does
 * not ship preset implementations.
 *
 * @param gameId stable game identifier
 * @param tableMinBet minimum allowed bet
 * @param tableMaxBet maximum allowed bet
 * @param handTotalRules rank to value lists for scoring
 * @param deckFactory builds the shoe before shuffle
 * @param shuffleStrategy shuffles the shoe
 * @param initialDealStrategy first deal pattern
 * @param dealerDrawPolicy when the dealer hits
 * @param payoutPolicy settlement credits
 * @param bustThreshold hand total above which the hand busts
 * @param naturalHandCardCount card count for a natural
 * @param doubleDownHandSize hand size allowed for double down
 * @param doubleDownStakeMultiplier bet multiplier after double
 * @author Michael Lei
 */
public record BlackjackRuleConfig(
    String gameId,
    int tableMinBet,
    int tableMaxBet,
    HandTotalRules handTotalRules,
    DeckFactory deckFactory,
    ShuffleStrategy shuffleStrategy,
    InitialDealStrategy initialDealStrategy,
    DealerDrawPolicy dealerDrawPolicy,
    BlackjackPayoutPolicy payoutPolicy,
    int bustThreshold,
    int naturalHandCardCount,
    int doubleDownHandSize,
    int doubleDownStakeMultiplier) {

  public BlackjackRuleConfig {
    Objects.requireNonNull(gameId, "gameId");
    Objects.requireNonNull(handTotalRules, "handTotalRules");
    Objects.requireNonNull(deckFactory, "deckFactory");
    Objects.requireNonNull(shuffleStrategy, "shuffleStrategy");
    Objects.requireNonNull(initialDealStrategy, "initialDealStrategy");
    Objects.requireNonNull(dealerDrawPolicy, "dealerDrawPolicy");
    Objects.requireNonNull(payoutPolicy, "payoutPolicy");
    if (tableMinBet < 1 || tableMaxBet < tableMinBet) {
      throw new IllegalArgumentException("table limits");
    }
    if (bustThreshold < 1) {
      throw new IllegalArgumentException("bustThreshold");
    }
    if (naturalHandCardCount < 1) {
      throw new IllegalArgumentException("naturalHandCardCount");
    }
    if (doubleDownHandSize < 1) {
      throw new IllegalArgumentException("doubleDownHandSize");
    }
    if (doubleDownStakeMultiplier < 1) {
      throw new IllegalArgumentException("doubleDownStakeMultiplier");
    }
  }
}
