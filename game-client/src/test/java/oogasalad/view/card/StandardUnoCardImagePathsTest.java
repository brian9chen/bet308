package oogasalad.view.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import oogasalad.model.data.Card;
import org.junit.jupiter.api.Test;

/**
 * @author Lydia Jung
 */
class StandardUnoCardImagePathsTest {

  @Test
  void faceImagePathIfApplicable_redReverse_usesRedReverseFilename() {
    String path =
        StandardUnoCardImagePaths.faceImagePathIfApplicable(
            new Card("r", "Red", "Reverse"));
    assertEquals("/images/standarduno/RED_Reverse.jpg", path);
  }

  @Test
  void faceImagePathIfApplicable_nullSuit_returnsNull() {
    assertNull(StandardUnoCardImagePaths.faceImagePathIfApplicable(new Card("x", null, "0")));
  }

  @Test
  void faceImagePathIfApplicable_wildUnknownRank_returnsNull() {
    assertNull(
        StandardUnoCardImagePaths.faceImagePathIfApplicable(
            new Card("w", "Wild", "NotWild")));
  }

  @Test
  void isUnoCard_nullOrNonUno_returnsFalse() {
    assertFalse(StandardUnoCardImagePaths.isUnoCard(null));
    assertFalse(StandardUnoCardImagePaths.isUnoCard(new Card("h", "Hearts", "2")));
  }

  @Test
  void isUnoCard_unoSuit_returnsTrue() {
    assertTrue(StandardUnoCardImagePaths.isUnoCard(new Card("u", "red", "5")));
  }
}
