package oogasalad.model.authoring.llm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * @author Michael Lei
 */
class AuthoringRequestTest {

  @Test
  void fromScratch_TextPrompt_StoresTextWithoutBaseJson() {
    AuthoringRequest req = AuthoringRequest.fromScratch("make a card game");
    assertFalse(req.hasBaseGame());
    assertNull(req.baseGameJson());
    assertEquals("make a card game", req.userPrompt());
  }

  @Test
  void variation_PromptWithJson_ExposesBaseGameJson() {
    AuthoringRequest req = AuthoringRequest.variation("6 players", "{\"meta\":{}}");
    assertTrue(req.hasBaseGame());
    assertEquals("{\"meta\":{}}", req.baseGameJson());
  }

  @Test
  void fromScratch_BlankOrWhitespace_ThrowsIllegalArgument() {
    assertThrows(IllegalArgumentException.class,
        () -> AuthoringRequest.fromScratch("   "));
  }

  @Test
  void variation_NullBaseJson_ThrowsNullPointer() {
    assertThrows(NullPointerException.class,
        () -> AuthoringRequest.variation("prompt", null));
  }

  @Test
  void variation_WhitespaceOnlyBaseJson_hasNoBaseGame() {
    AuthoringRequest req = AuthoringRequest.variation("tweak rules", "   \n\t  ");
    assertFalse(req.hasBaseGame());
  }

  @Test
  void hasBaseGame_trueWhenBaseJsonIsNonBlank() {
    assertTrue(AuthoringRequest.variation("x", "{ }").hasBaseGame());
  }
}
