package oogasalad.view.animation;

import javafx.util.Duration;

/**
 * Timings for table reveal choreography (pause before reveal, flip, gap, then optional peel). Poker
 * tables can reuse or supply their own instance; blackjack uses {@link #BLACKJACK_DEALER_DEFAULT}.
 *
 * @param pauseAfterStand        wait after the last player action before any dealer reveal
 * @param holeFlipDuration       length of the hole-card flip
 * @param gapAfterHoleBeforeTail pause after the flip before dealing peeled dealer hits
 * @param tailPeel               stagger/peel settings for each extra dealer card
 * @author Brian Chen
 */
public record RevealAnimationConfig(
    Duration pauseAfterStand,
    Duration holeFlipDuration,
    Duration gapAfterHoleBeforeTail,
    CardDealAnimator.DealAnimationConfig tailPeel) {

  public static final RevealAnimationConfig BLACKJACK_DEALER_DEFAULT =
      new RevealAnimationConfig(
          Duration.millis(520),
          Duration.millis(480),
          Duration.millis(280),
          new CardDealAnimator.DealAnimationConfig(
              Duration.millis(200), Duration.millis(260), -22, 0.9));
}
