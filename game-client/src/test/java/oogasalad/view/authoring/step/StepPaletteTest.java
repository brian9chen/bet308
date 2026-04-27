package oogasalad.view.authoring.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import oogasalad.model.authoring.Step;
import org.junit.jupiter.api.Test;

class StepPaletteTest {

  @Test
  void categories_DefaultMap_hasNonEmptyCategoryLists() {
    LinkedHashMap<String, List<StepPalette.Entry>> map = StepPalette.categories();
    assertFalse(map.isEmpty());
    assertFalse(map.values().stream().allMatch(List::isEmpty));
  }

  @Test
  void create_DealCardsEntry_producesDealFromDrawPile() {
    StepPalette.Entry deal =
        StepPalette.categories().get("Cards").stream()
            .filter(e -> e.label().equals("Deal cards"))
            .findFirst()
            .orElseThrow();
    Step s = deal.create();
    Step.Action a = (Step.Action) s;
    assertEquals("deal", a.action());
    assertEquals("drawPile", a.params().get("from"));
  }

  @Test
  void create_ifBranchEntry_producesIfWithConditionAndEmptyBranches() {
    StepPalette.Entry ifEntry =
        StepPalette.categories().get("Logic").stream()
            .filter(e -> e.label().equals("If branch"))
            .findFirst()
            .orElseThrow();
    Step s = ifEntry.create();
    Step.If branch = (Step.If) s;
    assertEquals("true", branch.condition());
    assertTrue(branch.thenSteps().isEmpty());
    assertTrue(branch.elseSteps().isEmpty());
  }
}
