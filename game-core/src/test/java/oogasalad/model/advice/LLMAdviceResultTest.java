package oogasalad.model.advice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * @author Lydia Jung
 */
class LLMAdviceResultTest {

  @Test
  void constructor_nullSuggestedAction_throwsNullPointerException() {
    assertThrows(
        NullPointerException.class,
        () -> new LLMAdviceResult(null, Map.of(), "r", "high", null));
  }

  @Test
  void constructor_nullRationale_throwsNullPointerException() {
    assertThrows(
        NullPointerException.class,
        () -> new LLMAdviceResult("fold", Map.of(), null, "high", null));
  }

  @Test
  void constructor_nullActionData_becomesEmptyMap() {
    LLMAdviceResult r = new LLMAdviceResult("call", null, "ok", "low", null);
    assertTrue(r.actionData().isEmpty());
  }

  @Test
  void constructor_blankConfidence_becomesUnknown() {
    LLMAdviceResult r = new LLMAdviceResult("call", Map.of(), "ok", "  ", null);
    assertEquals("unknown", r.confidence());
  }

  @Test
  void unavailable_buildsUnknownActionWithNoneConfidence() {
    LLMAdviceResult r = LLMAdviceResult.unavailable("offline", "raw");
    assertEquals("unknown", r.suggestedAction());
    assertEquals("offline", r.rationale());
    assertEquals("none", r.confidence());
    assertEquals("raw", r.rawResponse());
  }
}
