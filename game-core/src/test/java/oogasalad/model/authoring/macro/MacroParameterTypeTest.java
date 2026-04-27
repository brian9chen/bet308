package oogasalad.model.authoring.macro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * @author Lydia Jung
 */
class MacroParameterTypeTest {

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
  void fromWire_knownKeys_mapsToEnum(String wire, String expectedName) {
    MacroParameterType expected = MacroParameterType.valueOf(expectedName);
    assertEquals(expected, MacroParameterType.fromWire(wire));
    assertEquals(expected, MacroParameterType.fromWire("  " + wire + "  "));
  }

  @Test
  void fromWire_null_throwsIllegalArgumentException() {
    assertThrows(IllegalArgumentException.class, () -> MacroParameterType.fromWire(null));
  }

  @Test
  void fromWire_blank_throwsIllegalArgumentException() {
    assertThrows(IllegalArgumentException.class, () -> MacroParameterType.fromWire("   "));
  }

  @Test
  void fromWire_unknown_throwsIllegalArgumentException() {
    assertThrows(
        IllegalArgumentException.class, () -> MacroParameterType.fromWire("notARealType"));
  }
}
