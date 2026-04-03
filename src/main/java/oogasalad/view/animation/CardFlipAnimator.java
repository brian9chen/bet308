package oogasalad.view.animation;

import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.SequentialTransition;
import javafx.util.Duration;
import oogasalad.view.card.CardView;

/**
 * Generic face-down / face-up flip using a horizontal scale squeeze (classic 2D card flip). Use for
 * hole-card reveals, showdowns, or any game that needs a slow peel instead of an instant
 * {@link CardView#setFaceUp(boolean)}.
 *
 * <p>Game-specific <em>when</em> to flip (dealer hole after stand, poker river reveal, etc.) lives
 * in the table view or a small coordinator; this class only supplies the motion.
 *
 * @author Brian Chen
 */
public final class CardFlipAnimator {

  private CardFlipAnimator() {}

  /**
   * Builds a flip that scales X to 0, toggles face at the narrowest point, then scales back to 1.
   *
   * @param card          card node to animate
   * @param totalDuration full flip length (split evenly across shrink and grow)
   * @return sequential animation; not started
   */
  public static SequentialTransition buildFlipToFaceUp(CardView card, Duration totalDuration) {
    double halfMs = Math.max(8.0, totalDuration.toMillis() / 2.0);
    Duration half = Duration.millis(halfMs);

    ScaleTransition shrink = new ScaleTransition(half, card);
    shrink.setFromX(1);
    shrink.setToX(0);

    PauseTransition midpoint = new PauseTransition(Duration.millis(1));
    midpoint.setOnFinished(
        e -> {
          card.setFaceUp(true);
          card.setScaleX(0);
        });

    ScaleTransition grow = new ScaleTransition(half, card);
    grow.setFromX(0);
    grow.setToX(1);
    grow.setOnFinished(
        e -> {
          card.setScaleX(1);
          card.setScaleY(1);
        });

    return new SequentialTransition(shrink, midpoint, grow);
  }

  /**
   * Same as {@link #buildFlipToFaceUp} but ends face-down (e.g. mucking in poker).
   *
   * @param card          card node
   * @param totalDuration full flip length
   * @return sequential animation; not started
   */
  public static SequentialTransition buildFlipToFaceDown(CardView card, Duration totalDuration) {
    double halfMs = Math.max(8.0, totalDuration.toMillis() / 2.0);
    Duration half = Duration.millis(halfMs);

    ScaleTransition shrink = new ScaleTransition(half, card);
    shrink.setFromX(1);
    shrink.setToX(0);

    PauseTransition midpoint = new PauseTransition(Duration.millis(1));
    midpoint.setOnFinished(
        e -> {
          card.setFaceUp(false);
          card.setScaleX(0);
        });

    ScaleTransition grow = new ScaleTransition(half, card);
    grow.setFromX(0);
    grow.setToX(1);
    grow.setOnFinished(
        e -> {
          card.setScaleX(1);
          card.setScaleY(1);
        });

    return new SequentialTransition(shrink, midpoint, grow);
  }
}
