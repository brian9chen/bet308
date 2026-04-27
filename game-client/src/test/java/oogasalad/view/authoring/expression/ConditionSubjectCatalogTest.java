package oogasalad.view.authoring.expression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * @author Carrie Hang
 */
class ConditionSubjectCatalogTest {

  @Test
  void loadDefault_Catalog_nonEmptyOperatorsAndSubjects() {
    ConditionSubjectCatalog cat = ConditionSubjectCatalog.loadDefault();
    assertFalse(cat.operators().isEmpty(), "expected comparison operators");
    assertTrue(cat.operators().size() >= 4);
    assertFalse(cat.subjects().isEmpty(), "expected condition subjects");
    assertTrue(cat.subjects().size() >= 5);
  }

  @Test
  void operatorByToken_StandardComparators_presentInDefaultCatalog() {
    ConditionSubjectCatalog cat = ConditionSubjectCatalog.loadDefault();
    assertTrue(cat.operatorByToken(">").isPresent());
    assertTrue(cat.operatorByToken("==").isPresent());
    assertTrue(cat.operatorByToken("!=").isPresent());
  }

  @Test
  void expandLeft_CardCountAndTopCard_fillsZoneAndPropertySlots() {
    ConditionSubjectCatalog cat = ConditionSubjectCatalog.loadDefault();
    var sub = cat.subjectById("card_count_zone").orElseThrow();
    assertEquals("count('drawPile')", sub.expandLeft(Map.of("zone", "drawPile")));

    var top = cat.subjectById("top_card_prop").orElseThrow();
    assertEquals("topCardProp('hand', 'rank')", top.expandLeft(Map.of("zone", "hand", "cardProp", "rank")));
  }

  @Test
  void expandLeft_HandTotalCurrent_ignoresEmptySlotMap() {
    ConditionSubjectCatalog cat = ConditionSubjectCatalog.loadDefault();
    var sub = cat.subjectById("hand_total_current").orElseThrow();
    assertEquals("handTotal('hand_$player.id')", sub.expandLeft(Map.of()));
  }
}
