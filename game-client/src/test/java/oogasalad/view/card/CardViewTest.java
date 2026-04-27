package oogasalad.view.card;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.ArrayList;
import java.util.List;
import oogasalad.model.data.Card;
import org.junit.jupiter.api.Test;

/**
 * Tests the CardView class.
 * 
 * @author Brian Chen
 * @author Lydia Jung
 */
class CardViewTest {

  @Test
  void faceImagePathFor_Standard52Deck_resolvesOnClasspath() {
    for (Card card : standardDeck()) {
      String path = Standard52CardImagePaths.faceImagePathFor(card);
      assertNotNull(
          CardView.class.getResource(path),
          "missing PNG for " + card.getId() + " at " + path);
    }
  }

  @Test
  void faceDownImagePath_Standard_deckPngResolvesOnClasspath() {
    assertNotNull(CardView.class.getResource(Standard52CardImagePaths.faceDownImagePath()));
  }

  @Test
  void faceDownImagePath_UnoBack_resolvesOnClasspath() {
    assertNotNull(CardView.class.getResource(StandardUnoCardImagePaths.faceDownImagePath()));
  }

  @Test
  void faceImagePathIfApplicable_UnoRanksAndWilds_resolvesOnClasspath() {
    for (String color : new String[] {"Red", "Yellow", "Green", "Blue"}) {
      for (int n = 0; n <= 9; n++) {
        Card c = new Card("probe", color, String.valueOf(n));
        String path = StandardUnoCardImagePaths.faceImagePathIfApplicable(c);
        assertNotNull(path, color + " " + n);
        assertNotNull(CardView.class.getResource(path), path);
      }
      for (String rank : new String[] {"Skip", "Reverse", "DrawTwo"}) {
        Card c = new Card("probe", color, rank);
        String path = StandardUnoCardImagePaths.faceImagePathIfApplicable(c);
        assertNotNull(path, color + " " + rank);
        assertNotNull(CardView.class.getResource(path), path);
      }
    }
    Card wild = new Card("wild_of_wild", "Wild", "Wild");
    String wildPath = StandardUnoCardImagePaths.faceImagePathIfApplicable(wild);
    assertNotNull(wildPath);
    assertNotNull(CardView.class.getResource(wildPath), wildPath);
    Card wd4 = new Card("wilddrawfour_of_wild", "Wild", "WildDrawFour");
    String wd4Path = StandardUnoCardImagePaths.faceImagePathIfApplicable(wd4);
    assertNotNull(wd4Path);
    assertNotNull(CardView.class.getResource(wd4Path), wd4Path);
    assertNull(StandardUnoCardImagePaths.faceImagePathIfApplicable(
        new Card("2_of_hearts", "Hearts", "2")));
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
