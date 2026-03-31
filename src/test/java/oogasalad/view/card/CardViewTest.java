package oogasalad.view.card;

import static org.junit.jupiter.api.Assertions.assertNotNull;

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
}
