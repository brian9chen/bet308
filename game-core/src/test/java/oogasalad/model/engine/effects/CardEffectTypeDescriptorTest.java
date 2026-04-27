package oogasalad.model.engine.effects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CardEffectTypeDescriptorTest {

  @Test
  void supports_nullTrigger_false() {
    CardEffectTypeDescriptor d =
        new CardEffectTypeDescriptor(
            "id", "Name", "desc", Set.of(CardEffectTrigger.ON_PLAY), List.of());
    assertFalse(d.supports(null));
  }

  @Test
  void supports_declaredTrigger_true() {
    CardEffectTypeDescriptor d =
        new CardEffectTypeDescriptor(
            "id",
            "Name",
            "desc",
            Set.of(CardEffectTrigger.ON_DRAW, CardEffectTrigger.ON_DISCARD),
            List.of());
    assertTrue(d.supports(CardEffectTrigger.ON_DRAW));
    assertFalse(d.supports(CardEffectTrigger.ON_PLAY));
  }

  @Test
  void blankId_throws() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new CardEffectTypeDescriptor(
                "  ", "x", "d", Set.of(CardEffectTrigger.ON_PLAY), List.of()));
  }

  @Test
  void nullDisplayName_fallsBackToId() {
    CardEffectTypeDescriptor d =
        new CardEffectTypeDescriptor(
            "myId", null, null, Set.of(CardEffectTrigger.ON_PLAY), List.of());
    assertEquals("myId", d.displayName());
    assertEquals("", d.description());
  }

  @Test
  void emptySupportedTriggers_defaultsToOnPlay() {
    CardEffectTypeDescriptor d =
        new CardEffectTypeDescriptor("fx", "Fx", "d", Set.of(), List.of());
    assertEquals(Set.of(CardEffectTrigger.ON_PLAY), d.supportedTriggers());
  }
}
