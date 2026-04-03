package oogasalad.view.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.application.Platform;
import oogasalad.model.data.Card;
import oogasalad.model.rules.cards.StandardPlayingCards;
import oogasalad.view.animation.CardDealAnimator.DealAnimationConfig;
import oogasalad.view.board.HandView;
import oogasalad.view.card.CardView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link CardDealAnimator}.
 *
 * @author Brian Chen
 */
class CardDealAnimatorTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
      // toolkit already started
    }
  }

  private static List<Card> slice(int from, int to) {
    return StandardPlayingCards.singleDeckOrdered().subList(from, to);
  }

  @Test
  void isPrefixById_emptyPrefixAlwaysTrue() {
    List<Card> next = slice(0, 3);
    assertTrue(CardDealAnimator.isPrefixById(List.of(), next));
  }

  @Test
  void isPrefixById_matchingPrefixTrue() {
    List<Card> prev = slice(0, 2);
    List<Card> next = slice(0, 4);
    assertTrue(CardDealAnimator.isPrefixById(prev, next));
  }

  @Test
  void isPrefixById_shorterNextFalse() {
    List<Card> prev = slice(0, 3);
    List<Card> next = slice(0, 2);
    assertFalse(CardDealAnimator.isPrefixById(prev, next));
  }

  @Test
  void isPrefixById_mismatchMidSequenceFalse() {
    List<Card> prev = slice(0, 2);
    List<Card> next = List.of(prev.get(0), slice(10, 11).getFirst());
    assertFalse(CardDealAnimator.isPrefixById(prev, next));
  }

  @Test
  void applyInstant_rejectsNullArguments() {
    HandView hand = new HandView(30);
    assertThrows(NullPointerException.class, () -> CardDealAnimator.applyInstant(null, List.of()));
    assertThrows(
        NullPointerException.class, () -> CardDealAnimator.applyInstant(hand, null));
  }

  @Test
  void applyHandUpdate_notPrefix_replacesHandImmediately() {
    List<Card> prev = slice(0, 2);
    List<Card> next = slice(10, 12);
    HandView hand = new HandView(36);
    hand.setCards(prev);
    CardDealAnimator.applyHandUpdate(hand, prev, next, DealAnimationConfig.DEFAULT);
    assertEquals(2, hand.getChildren().size());
    assertEquals(
        next.get(1).getId(), ((CardView) hand.getChildren().get(1)).getCard().getId());
  }

  @Test
  void animateAppendPeeling_emptyTail_invokesOnFinished() {
    HandView hand = new HandView(40);
    hand.setCards(slice(0, 1));
    AtomicBoolean done = new AtomicBoolean();
    CardDealAnimator.animateAppendPeeling(
        hand, List.of(), DealAnimationConfig.DEFAULT, () -> done.set(true));
    assertTrue(done.get());
    assertEquals(1, hand.getChildren().size());
  }

  @Test
  void animateAppendPeeling_rejectsNullArguments() {
    HandView hand = new HandView(30);
    assertThrows(
        NullPointerException.class,
        () ->
            CardDealAnimator.animateAppendPeeling(
                null, List.of(), DealAnimationConfig.DEFAULT, null));
    assertThrows(
        NullPointerException.class,
        () ->
            CardDealAnimator.animateAppendPeeling(
                hand, null, DealAnimationConfig.DEFAULT, null));
    assertThrows(
        NullPointerException.class,
        () ->
            CardDealAnimator.animateAppendPeeling(hand, List.of(), null, null));
  }
}
