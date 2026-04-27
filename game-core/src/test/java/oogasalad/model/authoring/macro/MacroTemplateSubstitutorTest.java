package oogasalad.model.authoring.macro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.Map;
import org.junit.jupiter.api.Test;

class MacroTemplateSubstitutorTest {

  @Test
  void substitute_DeckAndZonePlaceholders_ReplacesInJson() {
    String raw = "{\"deck\": \"${deck}\", \"zone\": \"${zone}\"}";
    String out =
        MacroTemplateSubstitutor.substitute(
            raw, Map.of("deck", "unoDeck", "zone", "drawPile"));
    assertEquals("{\"deck\": \"unoDeck\", \"zone\": \"drawPile\"}", out);
  }

  @Test
  void substitute_PartialKeyMap_UnknownTokensPreserved() {
    String raw = "${known} and ${unknown}";
    String out = MacroTemplateSubstitutor.substitute(raw, Map.of("known", "yes"));
    assertEquals("yes and ${unknown}", out);
  }

  @Test
  void substitute_NullOrEmptyBindings_ReturnsUnchangedTemplate() {
    String template = "hello ${world}";
    assertEquals(template, MacroTemplateSubstitutor.substitute(template, null));
    assertEquals(template, MacroTemplateSubstitutor.substitute(template, Map.of()));
  }

  @Test
  void substitute_EmptyString_AnyMap_ReturnsEmpty() {
    assertEquals("", MacroTemplateSubstitutor.substitute("", Map.of("key", "val")));
  }

  @Test
  void substitute_RepeatedPlaceholder_AllOccurrencesReplaced() {
    String raw = "${x} + ${x}";
    String out = MacroTemplateSubstitutor.substitute(raw, Map.of("x", "1"));
    assertEquals("1 + 1", out);
    assertFalse(out.contains("${"), "no leftover placeholders");
  }
}
