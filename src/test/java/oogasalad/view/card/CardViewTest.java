package oogasalad.view.card;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import oogasalad.model.data.Card;
import oogasalad.model.rules.cards.StandardPlayingCards;
import org.junit.jupiter.api.Test;

/**
 * Tests the CardView class.
 * 
 * @author Brian Chen
 */
class CardViewTest {

  @Test
  void faceImagePathFor_everyStandardCard_hasClasspathResource() {
    for (var card : StandardPlayingCards.singleDeckOrdered()) {
      String path = Standard52CardImagePaths.faceImagePathFor(card);
      assertNotNull(
          CardView.class.getResource(path),
          "missing PNG for " + card.getId() + " at " + path);
    }
  }

  @Test
  void faceDownImagePath_resourcePresent() {
    assertNotNull(CardView.class.getResource(Standard52CardImagePaths.faceDownImagePath()));
  }

  @Test
  void unoFaceImagePaths_allBundled() {
    for (String color : new String[] {"Red", "Yellow", "Green", "Blue"}) {
      for (int n = 0; n <= 9; n++) {
        Card c = new Card("probe", color, String.valueOf(n), null);
        String path = StandardUnoCardImagePaths.faceImagePathIfApplicable(c);
        assertNotNull(path, color + " " + n);
        assertNotNull(CardView.class.getResource(path), path);
      }
      for (String rank : new String[] {"Skip", "Reverse", "DrawTwo"}) {
        Card c = new Card("probe", color, rank, null);
        String path = StandardUnoCardImagePaths.faceImagePathIfApplicable(c);
        assertNotNull(path, color + " " + rank);
        assertNotNull(CardView.class.getResource(path), path);
      }
    }
    Card wild = new Card("wild_of_wild", "Wild", "Wild", null);
    String wildPath = StandardUnoCardImagePaths.faceImagePathIfApplicable(wild);
    assertNotNull(wildPath);
    assertNotNull(CardView.class.getResource(wildPath), wildPath);
    Card wd4 = new Card("wilddrawfour_of_wild", "Wild", "WildDrawFour", null);
    String wd4Path = StandardUnoCardImagePaths.faceImagePathIfApplicable(wd4);
    assertNotNull(wd4Path);
    assertNotNull(CardView.class.getResource(wd4Path), wd4Path);
    assertNull(StandardUnoCardImagePaths.faceImagePathIfApplicable(
        new Card("2_of_hearts", "Hearts", "2", null)));
  }
}
