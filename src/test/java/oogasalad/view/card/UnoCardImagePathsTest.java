package oogasalad.view.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import oogasalad.model.data.Card;
import oogasalad.model.uno.UnoCardMapper;
import org.junit.jupiter.api.Test;

class UnoCardImagePathsTest {

  @Test
  void facePath_usesTypeIdAttribute() {
    Map<String, Object> attrs = new HashMap<>();
    attrs.put(UnoCardMapper.ATTR_UNO_TYPE_ID, "red_skip");
    Card c = new Card("red_skip__0", "red", "", attrs);
    assertEquals("/images/standarduno/red_skip.png", UnoCardImagePaths.faceImagePathFor(c));
  }

  @Test
  void archetypeBaseName_stripsSerialSuffixWithoutAttribute() {
    Card c = new Card("wild_plain__7", "wild", "wild", Map.of());
    assertEquals("wild_plain", UnoCardImagePaths.archetypeBaseName(c));
  }

  @Test
  void faceDown_isUnderUnocards() {
    assertTrue(UnoCardImagePaths.faceDownImagePath().endsWith("back.png"));
  }
}
