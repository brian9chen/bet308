package oogasalad.model.authoring.profile;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class AiProfileTest {

  @Test
  void id_lowercaseWireValues() {
    assertEquals("none", AiProfile.NONE.id());
    assertEquals("poker", AiProfile.POKER.id());
    assertEquals("ace_to_five_lowball", AiProfile.fromId("ace_to_five_lowball").id());
    assertEquals("uno", AiProfile.UNO.id());
  }

  @Test
  void fromId_nullOrBlank_returnsNone() {
    assertEquals(AiProfile.NONE, AiProfile.fromId(null));
    assertEquals(AiProfile.NONE, AiProfile.fromId(""));
    assertEquals(AiProfile.NONE, AiProfile.fromId("  \t "));
  }

  @Test
  void fromId_caseInsensitiveAndTrims() {
    assertEquals(AiProfile.POKER, AiProfile.fromId("POKER"));
    assertEquals("ace_to_five_lowball", AiProfile.fromId("  ACE_TO_FIVE_LOWBALL ").id());
    assertEquals(AiProfile.UNO, AiProfile.fromId("  Uno "));
    assertEquals(AiProfile.NONE, AiProfile.fromId("none"));
  }

  @Test
  void fromId_unknown_returnsNone() {
    assertEquals(AiProfile.NONE, AiProfile.fromId("blackjack"));
  }
}
