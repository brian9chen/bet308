package oogasalad.model.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class MacroTemplateSubstitutorTest {

  @Test
  void substitutesPlaceholdersInJson() {
    String raw = "{\"deck\": \"${deck}\", \"zone\": \"${zone}\"}";
    String out =
        MacroTemplateSubstitutor.substitute(
            raw, Map.of("deck", "unoDeck", "zone", "drawPile"));
    assertTrue(out.contains("\"unoDeck\""));
    assertTrue(out.contains("\"drawPile\""));
    assertEquals(-1, out.indexOf("${"));
  }
}
