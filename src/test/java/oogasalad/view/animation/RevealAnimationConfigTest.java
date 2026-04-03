package oogasalad.view.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javafx.util.Duration;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link RevealAnimationConfig}.
 *
 * @author Brian Chen
 */
class RevealAnimationConfigTest {

  @Test
  void blackjackDealerDefault_hasPositiveTimings() {
    RevealAnimationConfig c = RevealAnimationConfig.BLACKJACK_DEALER_DEFAULT;
    assertTrue(c.pauseAfterStand().toMillis() > 0);
    assertTrue(c.holeFlipDuration().toMillis() > 0);
    assertTrue(c.gapAfterHoleBeforeTail().toMillis() > 0);
    assertNotNull(c.tailPeel());
    assertTrue(c.tailPeel().peelDuration().toMillis() > 0);
  }

  @Test
  void recordConstructor_roundTripsComponents() {
    CardDealAnimator.DealAnimationConfig peel =
        new CardDealAnimator.DealAnimationConfig(
            Duration.millis(50), Duration.millis(80), -10, 0.88);
    RevealAnimationConfig c =
        new RevealAnimationConfig(
            Duration.millis(100), Duration.millis(200), Duration.millis(30), peel);
    assertEqualsDurationMillis(100, c.pauseAfterStand());
    assertEqualsDurationMillis(200, c.holeFlipDuration());
    assertEqualsDurationMillis(30, c.gapAfterHoleBeforeTail());
    assertEquals(peel, c.tailPeel());
  }

  private static void assertEqualsDurationMillis(double expected, Duration d) {
    assertEquals(expected, d.toMillis(), 0.001);
  }
}
