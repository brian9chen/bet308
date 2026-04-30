package oogasalad.model.ai.profile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import oogasalad.model.advice.LLMAdviceEngine.AdvicePromptBuilder;
import oogasalad.model.advice.LLMAdviceService.GameContextFactory;
import oogasalad.model.ai.AIDecisionEngine;
import oogasalad.model.ai.AIPlayerHandlerTest;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.llm.PromptBuilder;
import oogasalad.model.authoring.profile.AiProfile;
import oogasalad.model.runtime.GameState;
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
    assertEquals(
        List.of(AiProfile.POKER, AiProfile.ACE_TO_FIVE_LOWBALL, AiProfile.UNO),
        BuiltinAiProfileSupport.standardProfiles());
  }

  @Test
  void register_nullSupport_throwsNullPointer() {
    assertThrows(NullPointerException.class, () -> new AiProfileSupportRegistry().register(null));
  }

  @Test
  void register_supportWithNullProfile_throwsNullPointer() {
    AiProfileSupportRegistry registry = new AiProfileSupportRegistry();
    AiProfileSupport bad =
        new AiProfileSupport() {
          @Override
          public AiProfile profile() {
            return null;
          }

          @Override
          public GameContext createContext(GameState gameState, String playerId) {
            throw new UnsupportedOperationException();
          }

          @Override
          public AIDecisionEngine fallbackEngine() {
            throw new UnsupportedOperationException();
          }

          @Override
          public PromptBuilder promptBuilder() {
            throw new UnsupportedOperationException();
          }

          @Override
          public AdvicePromptBuilder advicePromptBuilder() {
            throw new UnsupportedOperationException();
          }

          @Override
          public GameContextFactory adviceContextFactory() {
            throw new UnsupportedOperationException();
          }
        };
    assertThrows(NullPointerException.class, () -> registry.register(bad));
  }

  @Test
  void all_returnsRegisteredSupportsAndIsUnmodifiable() {
    AiProfileSupportRegistry registry = new AiProfileSupportRegistry();
    AiProfileSupport poker = AIPlayerHandlerTest.customSupport(AiProfile.POKER, "call");
    registry.register(poker);
    assertEquals(1, registry.all().size());
    assertTrue(registry.all().contains(poker));
    assertThrows(UnsupportedOperationException.class, () -> registry.all().clear());
  }

  @Test
  void require_nullProfile_throwsIllegalArgument() {
    assertThrows(
        IllegalArgumentException.class, () -> new AiProfileSupportRegistry().require(null));
  }
}
