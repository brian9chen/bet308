package oogasalad.model.authoring;

import static org.junit.jupiter.api.Assertions.assertEquals;

import oogasalad.model.authoring.ZoneDefinition.EffectRole;
import org.junit.jupiter.api.Test;

class ZoneDefinitionEffectRoleTest {

  @Test
  void fromJson_nullBlankOrUnknown_mapsToNone() {
    assertEquals(EffectRole.NONE, EffectRole.fromJson(null));
    assertEquals(EffectRole.NONE, EffectRole.fromJson(""));
    assertEquals(EffectRole.NONE, EffectRole.fromJson("   "));
    assertEquals(EffectRole.NONE, EffectRole.fromJson("not_a_role"));
  }

  @Test
  void fromJson_caseInsensitive() {
    assertEquals(EffectRole.HAND, EffectRole.fromJson("hand"));
    assertEquals(EffectRole.HAND, EffectRole.fromJson("HAND"));
    assertEquals(EffectRole.PLAY, EffectRole.fromJson("Play"));
    assertEquals(EffectRole.DISCARD, EffectRole.fromJson("discard"));
  }

  @Test
  void fromJson_trimsWhitespace() {
    assertEquals(EffectRole.NONE, EffectRole.fromJson("  none  "));
  }
}
