package oogasalad.view.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import oogasalad.model.data.Card;
import org.junit.jupiter.api.Test;

/**
 * @author Lydia Jung
 */
class Standard52CardImagePathsTest {

  @Test
  void faceImagePathFor_mixedCaseId_lowercasesFileName() {
    Card c = new Card("Ace_of_Spades", "Spades", "Ace");
    assertEquals("/images/standard52/ace_of_spades.png", Standard52CardImagePaths.faceImagePathFor(c));
  }

  @Test
  void faceDownImagePath_resolvesOnClasspath() {
    assertNotNull(Standard52CardImagePaths.class.getResource(Standard52CardImagePaths.faceDownImagePath()));
  }
}
