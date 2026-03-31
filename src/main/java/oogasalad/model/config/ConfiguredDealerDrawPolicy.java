package oogasalad.model.config;

import java.util.Locale;
import java.util.Objects;
import oogasalad.model.data.Hand;
import oogasalad.model.rules.blackjack.BlackjackHandEvaluator;
import oogasalad.model.rules.blackjack.DealerDrawPolicy;

/**
 * Dealer hit/stand rule from {@link GameConfig.Blackjack#dealerStandsOn()}: hit below 17, stand on
 * hard 17, and soft 17 behavior per {@code SOFT17} / {@code S17} / {@code STAND_ON_SOFT_17}.
 *
 * @author Larry
 */
public final class ConfiguredDealerDrawPolicy implements DealerDrawPolicy {

  private static final int STAND_THRESHOLD = 17;

  private final boolean standOnSoft17;

  /**
   * @param dealerStandsOn JSON value such as {@code SOFT17} or {@code HARD17}; null defaults to hard
   *     17 stand
   */
  public ConfiguredDealerDrawPolicy(String dealerStandsOn) {
    String standsOn =
        Objects.requireNonNullElse(dealerStandsOn, "HARD17").toUpperCase(Locale.ROOT);
    this.standOnSoft17 =
        standsOn.equals("SOFT17")
            || standsOn.equals("S17")
            || standsOn.equals("STAND_ON_SOFT_17");
  }

  @Override
  public boolean shouldHit(Hand dealerHand, BlackjackHandEvaluator evaluator) {
    int total = evaluator.bestTotal(dealerHand);
    boolean soft = evaluator.isSoft(dealerHand);
    if (total < STAND_THRESHOLD) {
      return true;
    }
    if (total > STAND_THRESHOLD) {
      return false;
    }
    if (!soft) {
      return false;
    }
    return !standOnSoft17;
  }
}
