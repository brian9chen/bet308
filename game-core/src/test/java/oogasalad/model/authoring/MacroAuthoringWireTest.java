package oogasalad.model.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import oogasalad.model.authoring.macro.MacroAuthoringContext;
import oogasalad.model.authoring.macro.MacroIndexItem;
import oogasalad.model.authoring.macro.MacroParameterSpec;
import oogasalad.model.authoring.macro.MacroParameterType;
import oogasalad.model.authoring.macro.MacroScopes;
import oogasalad.model.authoring.macro.MacroSelection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests compact authoring macro wire types: MacroSelection, MacroIndexItem, MacroParameterSpec,
 * MacroAuthoringContext, and MacroParameterType.fromWire.
 */
class MacroAuthoringWireTest {

  @Test
  void macroSelection_fullClasspath_joinsScopeAndFile() {
    MacroIndexItem item = new MacroIndexItem("L", "setup.json", null, List.of());
    MacroSelection sel = new MacroSelection("macros/phases", item);
    assertEquals("/macros/phases/setup.json", sel.fullClasspath());
  }

  @Test
  void macroSelection_compactConstructor_rejectsNulls() {
    MacroIndexItem item = new MacroIndexItem("L", "f.json", null, List.of());
    assertThrows(NullPointerException.class, () -> new MacroSelection(null, item));
    assertThrows(NullPointerException.class, () -> new MacroSelection("macros/x", null));
  }

  @Test
  void macroIndexItem_normalizesNullParametersToEmptyList() {
    MacroIndexItem item = new MacroIndexItem("Label", "file.json", "poker", null);
    assertTrue(item.parameters().isEmpty());
  }

  @Test
  void macroIndexItem_rejectsBlankLabelOrFile() {
    assertThrows(IllegalArgumentException.class, () -> new MacroIndexItem(" ", "f.json", null, List.of()));
    assertThrows(IllegalArgumentException.class, () -> new MacroIndexItem("L", " ", null, List.of()));
  }

  @Test
  void macroParameterSpec_normalizesNullOptions() {
    MacroParameterSpec spec =
        new MacroParameterSpec("k", MacroParameterType.STRING, "lbl", "d", null);
    assertTrue(spec.options().isEmpty());
  }

  @Test
  void macroParameterSpec_rejectsBlankKey() {
    assertThrows(
        IllegalArgumentException.class,
        () -> new MacroParameterSpec(" ", MacroParameterType.STRING, "l", null, List.of()));
  }

  @Test
  void macroAuthoringContext_empty_allListsEmpty() {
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
  void macroAuthoringContext_idsFor_routesByParameterType() {
    MacroAuthoringContext ctx =
        new MacroAuthoringContext(
            List.of("d1"),
            List.of("z1"),
            List.of("pz1"),
            List.of("pool1"),
            List.of("p1"),
            List.of("ph1"),
            List.of("proc1"));
    assertEquals(List.of("d1"), ctx.idsFor(MacroParameterType.DECK_ID));
    assertEquals(List.of("z1"), ctx.idsFor(MacroParameterType.ZONE_ID));
    assertEquals(List.of("pz1"), ctx.idsFor(MacroParameterType.PER_PLAYER_ZONE_ID));
    assertEquals(List.of("pool1"), ctx.idsFor(MacroParameterType.POOL_ID));
    assertEquals(List.of("p1"), ctx.idsFor(MacroParameterType.PLAYER_ID));
    assertEquals(List.of("ph1"), ctx.idsFor(MacroParameterType.PHASE_NAME));
    assertEquals(List.of("proc1"), ctx.idsFor(MacroParameterType.PROCEDURE_NAME));
    assertTrue(ctx.idsFor(MacroParameterType.STRING).isEmpty());
    assertTrue(ctx.idsFor(MacroParameterType.INTEGER).isEmpty());
    assertTrue(ctx.idsFor(MacroParameterType.CHOICE).isEmpty());
  }

  @ParameterizedTest
  @CsvSource({
    "deckId, DECK_ID",
    "zoneId, ZONE_ID",
    "perPlayerZoneId, PER_PLAYER_ZONE_ID",
    "poolId, POOL_ID",
    "playerId, PLAYER_ID",
    "phaseName, PHASE_NAME",
    "procedureName, PROCEDURE_NAME",
    "string, STRING",
    "integer, INTEGER",
    "choice, CHOICE"
  })
  void macroParameterType_fromWire_mapsKnownTokens(String wire, MacroParameterType expected) {
    assertEquals(expected, MacroParameterType.fromWire(wire));
    assertEquals(expected, MacroParameterType.fromWire("  " + wire + "  "));
  }

  @Test
  void macroParameterType_fromWire_rejectsBlankOrUnknown() {
    assertThrows(IllegalArgumentException.class, () -> MacroParameterType.fromWire(null));
    assertThrows(IllegalArgumentException.class, () -> MacroParameterType.fromWire(" "));
    assertThrows(IllegalArgumentException.class, () -> MacroParameterType.fromWire("unknownType"));
  }

  @Test
  void macroScopes_constants_areStablePaths() {
    assertTrue(MacroScopes.DECKS.startsWith("macros/"));
    assertTrue(MacroScopes.PHASES.endsWith("phases"));
    assertTrue(MacroScopes.CARD_EFFECTS.contains("cardEffects"));
  }
}
