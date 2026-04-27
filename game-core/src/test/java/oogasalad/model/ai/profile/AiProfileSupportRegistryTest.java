package oogasalad.model.ai.profile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import oogasalad.model.ai.AIPlayerHandlerTest;
import oogasalad.model.authoring.profile.AiProfile;
import org.junit.jupiter.api.Test;

/**
 * Tests the registry backing AI profile support lookup.
 *
 * @author Allen Yao
 */
class AiProfileSupportRegistryTest {

  @Test
  void register_StubSupport_ResolvesByProfile() {
    AiProfileSupportRegistry registry = new AiProfileSupportRegistry();
    AiProfileSupport support = AIPlayerHandlerTest.customSupport(AiProfile.POKER, "call");

    registry.register(support);

    assertSame(support, registry.find(AiProfile.POKER).orElseThrow());
    assertSame(support, registry.require(AiProfile.POKER));
    assertTrue(registry.contains(AiProfile.POKER));
    assertEquals(1, registry.size());
  }

  @Test
  void find_UnknownOrNull_EmptyOrFalseContains() {
    AiProfileSupportRegistry registry = new AiProfileSupportRegistry();

    assertTrue(registry.find(AiProfile.UNO).isEmpty());
    assertFalse(registry.contains(AiProfile.UNO));
    assertFalse(registry.contains(null));
  }

  @Test
  void require_UnknownProfile_ThrowsIllegalArgument() {
    AiProfileSupportRegistry registry = new AiProfileSupportRegistry();

    assertThrows(IllegalArgumentException.class, () -> registry.require(AiProfile.UNO));
  }

  @Test
  void register_DuplicateProfile_ThrowsIllegalState() {
    AiProfileSupportRegistry registry = new AiProfileSupportRegistry();
    registry.register(AIPlayerHandlerTest.customSupport(AiProfile.POKER, "call"));

    assertThrows(
        IllegalStateException.class,
        () -> registry.register(AIPlayerHandlerTest.customSupport(AiProfile.POKER, "fold")));
  }

  @Test
  void withBuiltins_StandardProfiles_AreRegistered() {
    AiProfileSupportRegistry registry = AiProfileSupportRegistry.withBuiltins();

    for (AiProfile profile : BuiltinAiProfileSupport.standardProfiles()) {
      assertTrue(registry.contains(profile), "expected profile '" + profile.id() + "'");
    }
    assertEquals(List.of(AiProfile.POKER, AiProfile.UNO), BuiltinAiProfileSupport.standardProfiles());
  }
}
