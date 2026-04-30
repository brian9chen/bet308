package oogasalad.model.ai.profile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.List;
import oogasalad.model.advice.poker.PokerAdvicePromptBuilder;
import oogasalad.model.advice.uno.UnoAdvicePromptBuilder;
import oogasalad.model.ai.AlwaysCallEngine;
import oogasalad.model.ai.poker.PokerPromptBuilder;
import oogasalad.model.ai.uno.UnoFallbackEngine;
import oogasalad.model.ai.uno.UnoPromptBuilder;
import oogasalad.model.authoring.profile.AiProfile;
import org.junit.jupiter.api.Test;

/** Tests built-in profile wiring exposed via BuiltinAiProfileSupport. */
class BuiltinAiProfileSupportTest {

  @Test
  void standardProfiles_listsPokerThenUno() {
    assertEquals(
        List.of("poker", "ace_to_five_lowball", "uno"),
        BuiltinAiProfileSupport.standardProfiles().stream().map(AiProfile::id).toList());
  }

  @Test
  void registerAll_installsPokerAndUnoEnginesAndPromptBuilders() {
    AiProfileSupportRegistry registry = new AiProfileSupportRegistry();
    BuiltinAiProfileSupport.registerAll(registry);

    assertEquals(3, registry.size());

    AiProfileSupport poker = registry.require(AiProfile.POKER);
    assertInstanceOf(AlwaysCallEngine.class, poker.fallbackEngine());
    assertInstanceOf(PokerPromptBuilder.class, poker.promptBuilder());
    assertInstanceOf(PokerAdvicePromptBuilder.class, poker.advicePromptBuilder());
    assertNotNull(poker.adviceContextFactory());

    AiProfile lowball = AiProfile.fromId("ace_to_five_lowball");
    assertEquals("ace_to_five_lowball", lowball.id());
    AiProfileSupport lowballSupport = registry.require(lowball);
    assertEquals(
        "oogasalad.model.ai.poker.AceToFiveLowballEngine",
        lowballSupport.fallbackEngine().getClass().getName());
    assertEquals(
        "oogasalad.model.ai.poker.AceToFiveLowballPromptBuilder",
        lowballSupport.promptBuilder().getClass().getName());
    assertEquals(
        "oogasalad.model.advice.poker.AceToFiveLowballAdvicePromptBuilder",
        lowballSupport.advicePromptBuilder().getClass().getName());
    assertNotNull(lowballSupport.adviceContextFactory());

    AiProfileSupport uno = registry.require(AiProfile.UNO);
    assertInstanceOf(UnoFallbackEngine.class, uno.fallbackEngine());
    assertInstanceOf(UnoPromptBuilder.class, uno.promptBuilder());
    assertInstanceOf(UnoAdvicePromptBuilder.class, uno.advicePromptBuilder());
    assertNotNull(uno.adviceContextFactory());
  }
}
