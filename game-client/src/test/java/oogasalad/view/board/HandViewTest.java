package oogasalad.view.board;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import javafx.application.Platform;
import oogasalad.model.data.Card;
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
  void setCards_StandardCards_CreatesCardViewsInOrder() {
    List<Card> three = standardDeck().subList(0, 3);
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
  void setCardFaceUp_FirstIndexFalse_MarksOnlyThatSlotDown() {
    List<Card> two = standardDeck().subList(0, 2);
    HandView hand = new HandView(40);
    hand.setCards(two);
    hand.setCardFaceUp(0, false);
    assertFalse(((CardView) hand.getChildren().get(0)).isFaceUp());
    assertTrue(((CardView) hand.getChildren().get(1)).isFaceUp());
  }

  @Test
  void clearCards_AfterDealing_EmptiesChildren() {
    HandView hand = new HandView(30);
    hand.setCards(standardDeck().subList(0, 1));
    hand.clearCards();
    assertTrue(hand.getChildren().isEmpty());
  }

  private static List<Card> standardDeck() {
    String[] suits = {"Hearts", "Diamonds", "Clubs", "Spades"};
    String[] ranks = {
        "2", "3", "4", "5", "6", "7", "8", "9", "10", "Jack", "Queen", "King", "Ace"
    };
    List<Card> deck = new ArrayList<>(52);
    for (String suit : suits) {
      for (String rank : ranks) {
        deck.add(new Card(rank + "_of_" + suit, suit, rank));
      }
    }
    return deck;
  }
}
