package oogasalad.model.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import oogasalad.model.ai.llm.PromptBuilder;
import org.junit.jupiter.api.Test;

/**
 * Exercises default methods on PromptBuilder (system message and response parsing).
 */
class PromptBuilderDefaultMethodsTest {

  private final PromptBuilder onlyUserPrompt =
      (context, actionLog, legalActions) -> "stub user prompt";

  @Test
  void buildSystemMessage_default_returnsNull() {
    assertNull(onlyUserPrompt.buildSystemMessage());
  }

  @Test
  void parseResponse_nullOrBlank_returnsNull() {
    List<String> legal = List.of("fold", "call");
    assertNull(onlyUserPrompt.parseResponse(null, legal));
    assertNull(onlyUserPrompt.parseResponse("", legal));
    assertNull(onlyUserPrompt.parseResponse("   \t  ", legal));
  }

  @Test
  void parseResponse_caseInsensitiveSubstring_matchesFirstLegalInOrder() {
    List<String> legal = List.of("fold", "call");
    assertEquals(
        AIDecisionResult.of("fold"),
        onlyUserPrompt.parseResponse("I think FOLD is correct", legal));
    assertEquals(
        AIDecisionResult.of("call"),
        onlyUserPrompt.parseResponse("I will call", legal));
  }

  @Test
  void parseResponse_noLegalSubstring_returnsNull() {
    assertNull(onlyUserPrompt.parseResponse("I pass", List.of("fold", "call")));
  }

  @Test
  void parseResponse_prefersEarlierLegalWhenBothAppear() {
    List<String> legal = List.of("fold", "call");
    assertEquals(
        AIDecisionResult.of("fold"),
        onlyUserPrompt.parseResponse("call then fold", legal));
  }
}
