package oogasalad.model.engine.effects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CardEffectRegistryTest {

  private static CardEffectHandler stubHandler(String id) {
    return new CardEffectHandler() {
      @Override
      public CardEffectTypeDescriptor describe() {
        return new CardEffectTypeDescriptor(
            id, id, "stub", Set.of(CardEffectTrigger.ON_PLAY), List.of());
      }

      @Override
      public void apply(CardEffectContext ctx) {}
    };
  }

  @Test
  void register_StubHandler_SameInstanceFromFindOrRequire() {
    CardEffectRegistry registry = new CardEffectRegistry();
    CardEffectHandler h = stubHandler("alpha");
    registry.register(h);

    assertSame(h, registry.find("alpha").orElseThrow());
    assertSame(h, registry.require("alpha"));
    assertTrue(registry.contains("alpha"));
    assertEquals(1, registry.size());
  }

  @Test
  void find_UnknownIdOrNull_EmptyOrFalseContains() {
    CardEffectRegistry registry = new CardEffectRegistry();
    assertTrue(registry.find("missing").isEmpty());
    assertFalse(registry.contains("missing"));
    assertFalse(registry.contains(null));
  }

  @Test
  void require_UnknownId_ThrowsWithIdInMessage() {
    CardEffectRegistry registry = new CardEffectRegistry();
    IllegalArgumentException ex = assertThrows(
        IllegalArgumentException.class, () -> registry.require("missing"));
    assertTrue(ex.getMessage().contains("missing"));
  }

  @Test
  void register_DuplicateId_ThrowsIllegalState() {
    CardEffectRegistry registry = new CardEffectRegistry();
    registry.register(stubHandler("dup"));
    IllegalStateException ex = assertThrows(
        IllegalStateException.class, () -> registry.register(stubHandler("dup")));
    assertTrue(ex.getMessage().contains("dup"));
  }

  @Test
  void descriptors_ThreeRegisteredHandlers_OrderPreserved() {
    CardEffectRegistry registry = new CardEffectRegistry();
    registry.register(stubHandler("first"));
    registry.register(stubHandler("second"));
    registry.register(stubHandler("third"));

    List<String> ids = registry.descriptors().stream()
        .map(CardEffectTypeDescriptor::id)
        .toList();
    assertEquals(List.of("first", "second", "third"), ids);
  }

  @Test
  void withBuiltins_StandardSet_EightEffectIdsPresent() {
    CardEffectRegistry registry = CardEffectRegistry.withBuiltins();

    for (String id : List.of("skipNext", "reverseDirection", "penaltyDraw", "chooseColor",
        "setVar", "addScore", "extraTurn", "forceSwap")) {
      assertTrue(registry.contains(id), "expected built-in '" + id + "' to be registered");
    }
    assertEquals(8, registry.size());
  }
}
