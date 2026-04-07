package oogasalad.view.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import util.JfxPlatformFixture;

/**
 * Unit tests for {@link CardFlipAnimator}.
 *
 * @author Brian Chen
 * @author Lydia Jung
 */
class CardFlipAnimatorTest {

  @BeforeAll
  static void initJavaFX() {
    JfxPlatformFixture.initToolkitIfNeeded();
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  void buildFlip_isSequentialShrinkPauseGrow(boolean flipToFaceUp) {
    Card card = StandardPlayingCards.singleDeckOrdered().getFirst();
    CardView node = new CardView(card, 40);
    node.setFaceUp(!flipToFaceUp);
    SequentialTransition seq =
        flipToFaceUp
            ? CardFlipAnimator.buildFlipToFaceUp(node, Duration.millis(40))
            : CardFlipAnimator.buildFlipToFaceDown(node, Duration.millis(40));
    assertEquals(3, seq.getChildren().size());
    assertInstanceOf(ScaleTransition.class, seq.getChildren().getFirst());
    assertInstanceOf(PauseTransition.class, seq.getChildren().get(1));
    assertInstanceOf(ScaleTransition.class, seq.getChildren().get(2));
  }

  @Test
  void buildFlipToFaceUp_usesAtLeastEightMsPerHalf() {
    Card card = StandardPlayingCards.singleDeckOrdered().getFirst();
    CardView node = new CardView(card, 36);
    node.setFaceUp(false);
    SequentialTransition seq =
        CardFlipAnimator.buildFlipToFaceUp(node, Duration.millis(10));
    ScaleTransition shrink = (ScaleTransition) seq.getChildren().getFirst();
    assertTrue(shrink.getDuration().toMillis() >= 8.0);
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  void playFlip_reachesExpectedFaceState(boolean flipToFaceUp) throws InterruptedException {
    Card card = StandardPlayingCards.singleDeckOrdered().getFirst();
    CardView node = new CardView(card, 32);
    node.setFaceUp(!flipToFaceUp);
    SequentialTransition seq =
        flipToFaceUp
            ? CardFlipAnimator.buildFlipToFaceUp(node, Duration.millis(48))
            : CardFlipAnimator.buildFlipToFaceDown(node, Duration.millis(48));
    Platform.runLater(seq::play);
    Thread.sleep(250);
    assertEquals(flipToFaceUp, node.isFaceUp());
  }
}
