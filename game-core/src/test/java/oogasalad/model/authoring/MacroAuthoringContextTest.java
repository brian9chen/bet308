package oogasalad.model.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import oogasalad.model.authoring.macro.MacroAuthoringContext;
import oogasalad.model.authoring.macro.MacroParameterType;
import org.junit.jupiter.api.Test;

class MacroAuthoringContextTest {

  @Test
  void empty_NoArgs_ReturnsContextWhereAllListsAreEmpty() {
    MacroAuthoringContext ctx = MacroAuthoringContext.empty();

    assertTrue(ctx.deckIds().isEmpty());
    assertTrue(ctx.zoneIds().isEmpty());
    assertTrue(ctx.perPlayerZoneIds().isEmpty());
    assertTrue(ctx.poolIds().isEmpty());
    assertTrue(ctx.playerIds().isEmpty());
    assertTrue(ctx.phaseNames().isEmpty());
    assertTrue(ctx.procedureNames().isEmpty());
  }

  @Test
  void constructor_AnyMutableInputList_DefensiveCopiesEachField() {
    List<String> decks = new java.util.ArrayList<>(List.of("d1"));
    List<String> zones = new java.util.ArrayList<>(List.of("z1"));
    MacroAuthoringContext ctx = new MacroAuthoringContext(
        decks, zones, List.of("h_p1"), List.of("pool1"),
        List.of("p1"), List.of("setup"), List.of("proc1"));

    decks.add("d2");
    zones.clear();

    assertEquals(List.of("d1"), ctx.deckIds());
    assertEquals(List.of("z1"), ctx.zoneIds());
    assertThrows(UnsupportedOperationException.class, () -> ctx.deckIds().add("nope"));
  }

  @Test
  void idsFor_EachIdParameterType_ReturnsBackingListForType() {
    MacroAuthoringContext ctx = new MacroAuthoringContext(
        List.of("d"), List.of("z"), List.of("ppz"), List.of("po"),
        List.of("pl"), List.of("ph"), List.of("pr"));

    assertEquals(List.of("d"), ctx.idsFor(MacroParameterType.DECK_ID));
    assertEquals(List.of("z"), ctx.idsFor(MacroParameterType.ZONE_ID));
    assertEquals(List.of("ppz"), ctx.idsFor(MacroParameterType.PER_PLAYER_ZONE_ID));
    assertEquals(List.of("po"), ctx.idsFor(MacroParameterType.POOL_ID));
    assertEquals(List.of("pl"), ctx.idsFor(MacroParameterType.PLAYER_ID));
    assertEquals(List.of("ph"), ctx.idsFor(MacroParameterType.PHASE_NAME));
    assertEquals(List.of("pr"), ctx.idsFor(MacroParameterType.PROCEDURE_NAME));
  }

  @Test
  void idsFor_FreeTextOrNumericTypes_ReturnsEmptyList() {
    MacroAuthoringContext ctx = new MacroAuthoringContext(
        List.of("d"), List.of("z"), List.of("ppz"), List.of("po"),
        List.of("pl"), List.of("ph"), List.of("pr"));

    assertTrue(ctx.idsFor(MacroParameterType.STRING).isEmpty());
    assertTrue(ctx.idsFor(MacroParameterType.INTEGER).isEmpty());
    assertTrue(ctx.idsFor(MacroParameterType.CHOICE).isEmpty());
  }
}
