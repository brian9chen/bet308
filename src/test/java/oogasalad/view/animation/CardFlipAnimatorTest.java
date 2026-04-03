package oogasalad.view.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.SequentialTransition;
import javafx.application.Platform;
import javafx.util.Duration;
import oogasalad.model.data.Card;
import oogasalad.model.rules.cards.StandardPlayingCards;
import oogasalad.view.card.CardView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link CardFlipAnimator}.
 *
 * @author Brian Chen
 */
class CardFlipAnimatorTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
      // toolkit already started
    }
  }

  @Test
  void buildFlipToFaceUp_isSequentialShrinkPauseGrow() {
    Card card = StandardPlayingCards.singleDeckOrdered().getFirst();
    CardView node = new CardView(card, 40);
    node.setFaceUp(false);
    SequentialTransition seq =
        CardFlipAnimator.buildFlipToFaceUp(node, Duration.millis(40));
    assertEquals(3, seq.getChildren().size());
    assertInstanceOf(ScaleTransition.class, seq.getChildren().getFirst());
    assertInstanceOf(PauseTransition.class, seq.getChildren().get(1));
    assertInstanceOf(ScaleTransition.class, seq.getChildren().get(2));
  }

  @Test
  void buildFlipToFaceDown_isSequentialShrinkPauseGrow() {
    Card card = StandardPlayingCards.singleDeckOrdered().getFirst();
    CardView node = new CardView(card, 40);
    node.setFaceUp(true);
    SequentialTransition seq =
        CardFlipAnimator.buildFlipToFaceDown(node, Duration.millis(40));
    assertEquals(3, seq.getChildren().size());
  }

  @Test
  void buildFlipToFaceUp_usesAtLeastEightMsPerHalf() {
    Card card = StandardPlayingCards.singleDeckOrdered().getFirst();
    CardView node = new CardView(card, 36);
    SequentialTransition seq =
        CardFlipAnimator.buildFlipToFaceUp(node, Duration.millis(10));
    ScaleTransition shrink = (ScaleTransition) seq.getChildren().getFirst();
    assertTrue(shrink.getDuration().toMillis() >= 8.0);
  }

  @Test
  void playFlipToFaceUp_setsFaceUpAtEnd() throws InterruptedException {
    Card card = StandardPlayingCards.singleDeckOrdered().getFirst();
    CardView node = new CardView(card, 32);
    node.setFaceUp(false);
    SequentialTransition seq =
        CardFlipAnimator.buildFlipToFaceUp(node, Duration.millis(48));
    seq.setOnFinished(e -> assertTrue(node.isFaceUp()));
    Platform.runLater(seq::play);
    Thread.sleep(250);
    assertTrue(node.isFaceUp());
  }

  @Test
  void playFlipToFaceDown_setsFaceDownAtEnd() throws InterruptedException {
    Card card = StandardPlayingCards.singleDeckOrdered().getFirst();
    CardView node = new CardView(card, 32);
    node.setFaceUp(true);
    SequentialTransition seq =
        CardFlipAnimator.buildFlipToFaceDown(node, Duration.millis(48));
    seq.setOnFinished(e -> assertFalse(node.isFaceUp()));
    Platform.runLater(seq::play);
    Thread.sleep(250);
    assertFalse(node.isFaceUp());
  }
}
