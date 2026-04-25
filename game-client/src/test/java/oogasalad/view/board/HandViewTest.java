package oogasalad.view.board;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import javafx.application.Platform;
import oogasalad.model.data.Card;
import oogasalad.model.rules.cards.StandardPlayingCards;
import oogasalad.view.card.CardView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Tests the HandView class.
 * 
 * @author Brian Chen
 */
class HandViewTest {

  @BeforeAll
  static void initJavaFX() {
    try {
      Platform.startup(() -> {});
    } catch (IllegalStateException ignored) {
      // toolkit already started (e.g. another test)
    }
  }

  @Test
  void setCards_StandardCards_createsCardViewsInOrder() {
    List<Card> three =
        StandardPlayingCards.singleDeckOrdered().subList(0, 3);
    HandView hand = new HandView(50);
    hand.setCards(three);
    assertEquals(3, hand.getChildren().size());
    for (int i = 0; i < 3; i++) {
      CardView cv = (CardView) hand.getChildren().get(i);
      assertEquals(three.get(i).getId(), cv.getCard().getId());
      assertTrue(cv.isFaceUp());
    }
  }

  @Test
  void setCardFaceUp_FirstIndexFalse_marksOnlyThatSlotDown() {
    List<Card> two =
        StandardPlayingCards.singleDeckOrdered().subList(0, 2);
    HandView hand = new HandView(40);
    hand.setCards(two);
    hand.setCardFaceUp(0, false);
    assertFalse(((CardView) hand.getChildren().get(0)).isFaceUp());
    assertTrue(((CardView) hand.getChildren().get(1)).isFaceUp());
  }

  @Test
  void clearCards_AfterDealing_emptiesChildren() {
    HandView hand = new HandView(30);
    hand.setCards(StandardPlayingCards.singleDeckOrdered().subList(0, 1));
    hand.clearCards();
    assertTrue(hand.getChildren().isEmpty());
  }
}
