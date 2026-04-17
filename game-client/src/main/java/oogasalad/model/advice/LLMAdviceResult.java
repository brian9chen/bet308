package oogasalad.model.advice;

import java.util.Map;
import java.util.Objects;

/**
 * Immutable advice payload returned to a human player.
 *
 * @param suggestedAction recommended legal action keyword (e.g. "call", "fold", "raise")
 * @param actionData optional structured action metadata (e.g. "raiseAmount" -> 200)
 * @param rationale short natural-language explanation of the recommendation
 * @param confidence confidence label reported by the advice engine (e.g. "high", "medium", "low")
 * @param rawResponse optional raw model output retained for debugging
 * @author Carrie Hang
 */
public record LLMAdviceResult(
    String suggestedAction,
    Map<String, Object> actionData,
    String rationale,
    String confidence,
    String rawResponse
) {

  private static final String DEFAULT_CONFIDENCE = "unknown";

  public LLMAdviceResult {
    Objects.requireNonNull(suggestedAction, "suggestedAction");
    Objects.requireNonNull(rationale, "rationale");
    if (actionData == null) {
      actionData = Map.of();
    }
    if (confidence == null || confidence.isBlank()) {
      confidence = DEFAULT_CONFIDENCE;
    }
  }

  public static LLMAdviceResult of(String suggestedAction, String rationale) {
    return new LLMAdviceResult(suggestedAction, Map.of(), rationale, DEFAULT_CONFIDENCE, null);
  }

  public static LLMAdviceResult withData(
      String suggestedAction, Map<String, Object> actionData, String rationale, String confidence) {
    return new LLMAdviceResult(suggestedAction, actionData, rationale, confidence, null);
  }

  public static LLMAdviceResult unavailable(String rationale, String rawResponse) {
    return new LLMAdviceResult("unknown", Map.of(), rationale, "none", rawResponse);
  }
}
