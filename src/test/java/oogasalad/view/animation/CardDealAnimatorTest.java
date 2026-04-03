package oogasalad.view.animation;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import oogasalad.model.data.Card;
import oogasalad.model.rules.cards.StandardPlayingCards;
import org.junit.jupiter.api.Test;

class CardDealAnimatorTest {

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
}
