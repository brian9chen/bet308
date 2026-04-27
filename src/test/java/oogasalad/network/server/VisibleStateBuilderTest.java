package oogasalad.network.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.Map;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.runtime.CardInstance;
import oogasalad.network.protocol.WireCardDto;
import org.junit.jupiter.api.Test;

/**
 * @author Lydia Jung
 */
class VisibleStateBuilderTest {

  @Test
  void toWireCard_ownerOnly_OwnerGetsFaceUpCardType() throws Exception {
    Map<String, ZoneDefinition> zones = Map.of(
        "hand", new ZoneDefinition("hand", null, Map.of("default", "ownerOnly"), "list", true));
    WireCardDto dto = invokeToWireCard("hand_P1", new CardInstance("c1", "2_of_red", false), zones, "P1");
    assertEquals("2_of_red", dto.cardTypeId());
    assertTrue(dto.faceUp());
  }

  @Test
  void toWireCard_ownerOnly_OpponentGetsHiddenCard() throws Exception {
    Map<String, ZoneDefinition> zones = Map.of(
        "hand", new ZoneDefinition("hand", null, Map.of("default", "ownerOnly"), "list", true));
    WireCardDto dto = invokeToWireCard("hand_P1", new CardInstance("c1", "2_of_red", true), zones, "P2");
    assertNull(dto.cardTypeId());
    assertFalse(dto.faceUp());
  }

  @Test
  void toWireCard_faceUp_AllPlayersSeeFaceUpCardType() throws Exception {
    Map<String, ZoneDefinition> zones = Map.of(
        "discardPile",
        new ZoneDefinition("discardPile", null, Map.of("default", "faceUp"), "stack", false));
    WireCardDto dto =
        invokeToWireCard("discardPile", new CardInstance("c1", "2_of_red", false), zones, "P2");
    assertEquals("2_of_red", dto.cardTypeId());
    assertTrue(dto.faceUp());
  }

  @Test
  void toWireCard_faceDown_AllPlayersSeeHiddenCard() throws Exception {
    Map<String, ZoneDefinition> zones = Map.of(
        "drawPile", new ZoneDefinition("drawPile", null, Map.of("default", "faceDown"), "stack", false));
    WireCardDto dto = invokeToWireCard("drawPile", new CardInstance("c1", "2_of_red", true), zones, "P1");
    assertNull(dto.cardTypeId());
    assertFalse(dto.faceUp());
  }

  private static WireCardDto invokeToWireCard(
      String zoneId, CardInstance card, Map<String, ZoneDefinition> zones, String viewer) throws Exception {
    Method method = VisibleStateBuilder.class.getDeclaredMethod(
        "toWireCard", String.class, CardInstance.class, Map.class, String.class);
    method.setAccessible(true);
    return (WireCardDto) method.invoke(null, zoneId, card, zones, viewer);
  }
}
