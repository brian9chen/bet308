package oogasalad.view.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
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
    List<String> candidates = UnoCardImagePaths.faceImagePathCandidatesFor(c);
    assertTrue(candidates.contains("/images/standarduno/Red_Skip.jpg"));
  }

  @Test
  void archetypeBaseName_stripsSerialSuffixWithoutAttribute() {
    Card c = new Card("wild_plain__7", "wild", "wild", Map.of());
    assertEquals("wild_plain", UnoCardImagePaths.archetypeBaseName(c));
  }

  @Test
  void faceDown_includesBundledBackJpeg() {
    assertTrue(UnoCardImagePaths.faceDownImagePathCandidates().contains("/images/standarduno/uno_back.jpg"));
  }

  @Test
  void assetBase_redReverse_triesRedUppercaseFirst() {
    List<String> bases = UnoCardImagePaths.assetBaseNamesForUnoTypeId("red_reverse");
    assertEquals(List.of("RED_Reverse", "Red_Reverse"), bases);
  }
}
