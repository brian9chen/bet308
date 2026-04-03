package oogasalad.view.animation;

import java.util.List;
import java.util.Objects;
import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.util.Duration;
import oogasalad.model.data.Card;
import oogasalad.view.board.HandView;
import oogasalad.view.card.CardView;

/**
 * Reusable deal / peel-in animation for {@link HandView}. When the new card list extends the
 * previous one (same cards in order, then more appended), only the new tail animates with a stagger.
 * Otherwise the hand updates instantly (reset, reorder, or shrink).
 *
 * <p>Use from any game table (blackjack, poker, etc.) after mutating model hands: keep a snapshot of
 * the last rendered cards and pass it together with the new list.
 *
 * @author Brian Chen
 */
public final class CardDealAnimator {

  /**
   * Tuning for staggered peel timing.
   *
   * @param staggerBetweenStarts delay before each new card's peel begins (ms)
   * @param peelDuration         length of each card's peel motion
   * @param startTranslateY      vertical offset (negative = from above)
   * @param startScale           initial uniform scale (0.85–0.92 reads well)
   */
  public record DealAnimationConfig(
      Duration staggerBetweenStarts,
      Duration peelDuration,
      double startTranslateY,
      double startScale) {

    public static final DealAnimationConfig DEFAULT =
        new DealAnimationConfig(Duration.millis(130), Duration.millis(220), -28, 0.9);
  }

  private CardDealAnimator() {}

  /**
   * Updates a hand view, animating only newly appended cards when {@code previous} is a prefix of
   * {@code next} by card id. Must run on the JavaFX application thread.
   *
   * @param handView target hand row
   * @param previous cards last shown (same order); null treated as empty
   * @param next     current model order; must not be null
   * @param config   timing; use {@link DealAnimationConfig#DEFAULT} for normal play
   */
  public static void applyHandUpdate(
      HandView handView,
      List<Card> previous,
      List<Card> next,
      DealAnimationConfig config) {
    Objects.requireNonNull(handView, "handView");
    Objects.requireNonNull(next, "next");
    Objects.requireNonNull(config, "config");

    List<Card> prev = previous != null ? List.copyOf(previous) : List.of();

    if (!isPrefixById(prev, next)) {
      handView.stopActiveDealAnimation();
      handView.setCards(next);
      return;
    }

    int firstNew = prev.size();
    if (firstNew >= next.size()) {
      return;
    }

    handView.stopActiveDealAnimation();
    handView.setCards(next);

    for (int i = firstNew; i < next.size(); i++) {
      preparePeelStart(handView.getCardViewAt(i), config);
    }

    Timeline timeline = buildPeelTimeline(handView, firstNew, next.size(), config, null);
    handView.setActiveDealTimeline(timeline);
    timeline.play();
  }

  /**
   * Appends new {@link CardView} nodes to the end of a hand and runs the same peel stagger as
   * {@link #applyHandUpdate} without clearing existing slots. For dealer reveals or poker streets
   * where earlier cards stay on screen.
   *
   * @param handView row to extend
   * @param tail     cards to append in order; empty is a no-op aside from {@code onFinished}
   * @param config   peel timing
   * @param onFinished run after the last peel finishes (may be null)
   */
  public static void animateAppendPeeling(
      HandView handView, List<Card> tail, DealAnimationConfig config, Runnable onFinished) {
    Objects.requireNonNull(handView, "handView");
    Objects.requireNonNull(tail, "tail");
    Objects.requireNonNull(config, "config");
    handView.stopActiveDealAnimation();
    if (tail.isEmpty()) {
      if (onFinished != null) {
        onFinished.run();
      }
      return;
    }
    for (Card c : tail) {
      handView.getChildren().add(new CardView(c, handView.getCardFitWidth()));
    }
    int start = handView.getChildren().size() - tail.size();
    int end = handView.getChildren().size();
    for (int i = start; i < end; i++) {
      preparePeelStart(handView.getCardViewAt(i), config);
    }
    Timeline timeline = buildPeelTimeline(handView, start, end, config, onFinished);
    handView.setActiveDealTimeline(timeline);
    timeline.play();
  }

  /**
   * Rebuilds all card nodes immediately with no animation. Cancels any active deal timeline.
   */
  public static void applyInstant(HandView handView, List<Card> next) {
    Objects.requireNonNull(handView, "handView");
    Objects.requireNonNull(next, "next");
    handView.stopActiveDealAnimation();
    handView.setCards(next);
  }

  public static boolean isPrefixById(List<Card> previous, List<Card> next) {
    if (next.size() < previous.size()) {
      return false;
    }
    for (int i = 0; i < previous.size(); i++) {
      if (!previous.get(i).getId().equals(next.get(i).getId())) {
        return false;
      }
    }
    return true;
  }

  private static void preparePeelStart(CardView cardView, DealAnimationConfig config) {
    cardView.setOpacity(0);
    cardView.setTranslateY(config.startTranslateY());
    cardView.setScaleX(config.startScale());
    cardView.setScaleY(config.startScale());
  }

  /**
   * KeyFrames at exactly 0 ms often never run: the timeline cycle length becomes 0 and JavaFX can
   * skip firing handlers, leaving new cards stuck at opacity 0 until the next full setCards.
   */
  private static final double MIN_KEYFRAME_DELAY_MS = 1.0;

  private static Timeline buildPeelTimeline(
      HandView handView,
      int fromIndex,
      int toExclusive,
      DealAnimationConfig config,
      Runnable onFinishedExtra) {
    Timeline timeline = new Timeline();
    double staggerMs = config.staggerBetweenStarts().toMillis();
    for (int i = fromIndex; i < toExclusive; i++) {
      int slot = i;
      double delayMs = MIN_KEYFRAME_DELAY_MS + (i - fromIndex) * staggerMs;
      KeyFrame kf =
          new KeyFrame(
              Duration.millis(delayMs),
              e -> playPeel(handView.getCardViewAt(slot), config));
      timeline.getKeyFrames().add(kf);
    }
    timeline.setOnFinished(
        e -> {
          handView.clearActiveDealTimeline();
          if (onFinishedExtra != null) {
            onFinishedExtra.run();
          }
        });
    return timeline;
  }

  private static void playPeel(CardView cardView, DealAnimationConfig config) {
    Duration d = config.peelDuration();
    FadeTransition fade = new FadeTransition(d, cardView);
    fade.setFromValue(0);
    fade.setToValue(1);

    TranslateTransition move = new TranslateTransition(d, cardView);
    move.setFromY(config.startTranslateY());
    move.setToY(0);

    ScaleTransition sx = new ScaleTransition(d, cardView);
    sx.setFromX(config.startScale());
    sx.setToX(1);
    ScaleTransition sy = new ScaleTransition(d, cardView);
    sy.setFromY(config.startScale());
    sy.setToY(1);

    ParallelTransition peel = new ParallelTransition(fade, move, sx, sy);
    peel.setOnFinished(
        e -> {
          cardView.setOpacity(1);
          cardView.setTranslateY(0);
          cardView.setScaleX(1);
          cardView.setScaleY(1);
        });
    peel.play();
  }
}
