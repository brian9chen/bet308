package oogasalad.model.advice;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;
import oogasalad.model.ai.llm.LLMClient;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Core LLM-backed advice engine for human players.
 *
 * <p>This class is intentionally stateless and depends on injected abstractions so it can be
 * reused across games and tested with mock clients/builders.
 *
 * @author Carrie Hang
 */
public class LLMAdviceEngine {

  private static final Logger LOG = LogManager.getLogger(LLMAdviceEngine.class);

  private final LLMClient llmClient;
  private final AdvicePromptBuilder promptBuilder;

  public LLMAdviceEngine(LLMClient llmClient, AdvicePromptBuilder promptBuilder) {
    this.llmClient = Objects.requireNonNull(llmClient, "llmClient");
    this.promptBuilder = Objects.requireNonNull(promptBuilder, "promptBuilder");
  }

  /**
   * Generates advice for a single human decision point.
   *
   * @param context player-specific game snapshot
   * @param actionLog chronological hand actions (read-only input)
   * @param legalActions legal actions at this decision point
   * @return structured advice payload, with graceful fallback on failure
   */
  public LLMAdviceResult advise(
      GameContext context, HandActionLog actionLog, List<String> legalActions) {
    Objects.requireNonNull(context, "context");
    Objects.requireNonNull(legalActions, "legalActions");
    if (legalActions.isEmpty()) {
      return LLMAdviceResult.unavailable("No legal actions available for advice.", null);
    }

    try {
      String systemMessage = promptBuilder.buildSystemMessage();
      String userPrompt = promptBuilder.buildPrompt(context, actionLog, legalActions);
      String raw = (systemMessage != null && !systemMessage.isBlank())
          ? llmClient.complete(systemMessage, userPrompt)
          : llmClient.complete(userPrompt);
      return parse(raw, legalActions);
    } catch (Exception e) {
      LOG.warn("Human advice request failed: {}", e.getMessage(), e);
      return LLMAdviceResult.unavailable(
          "Advice is temporarily unavailable. Please choose from the legal actions.", null);
    }
  }

  private LLMAdviceResult parse(String raw, List<String> legalActions) {
    if (raw == null || raw.isBlank()) {
      return LLMAdviceResult.unavailable(
          "The model returned an empty response. Please choose from the legal actions.", raw);
    }

    try {
      JsonObject obj = JsonParser.parseString(raw).getAsJsonObject();
      String suggestedAction = obj.has("suggestedAction")
          ? obj.get("suggestedAction").getAsString().trim().toLowerCase()
          : "";
      String rationale = obj.has("rationale")
          ? obj.get("rationale").getAsString().trim()
          : "";
      String confidence = obj.has("confidence")
          ? obj.get("confidence").getAsString().trim().toLowerCase()
          : "unknown";

      if (!legalActions.contains(suggestedAction)) {
        suggestedAction = pickSafeAction(legalActions);
      }
      if (rationale.isBlank()) {
        rationale = "This recommendation is based on the current game state and legal actions.";
      }

      if ("raise".equals(suggestedAction) && obj.has("raiseAmount")) {
        int raiseAmount = obj.get("raiseAmount").getAsInt();
        if (raiseAmount > 0) {
          return new LLMAdviceResult(
              suggestedAction, Map.of("raiseAmount", raiseAmount), rationale, confidence, raw);
        }
      }
      return new LLMAdviceResult(suggestedAction, Map.of(), rationale, confidence, raw);
    } catch (Exception parseException) {
      LOG.warn("Failed to parse human advice JSON response: {}", raw, parseException);
      String fallbackAction = pickSafeAction(legalActions);
      return new LLMAdviceResult(
          fallbackAction,
          Map.of(),
          "Could not parse structured advice. Consider the suggested safe action.",
          "low",
          raw);
    }
  }

  private String pickSafeAction(List<String> legalActions) {
    if (legalActions.contains("check")) {
      return "check";
    }
    if (legalActions.contains("call")) {
      return "call";
    }
    return legalActions.getFirst();
  }

  /**
   * Prompt contract used by the advice engine. This is intentionally separate from existing
   * AI auto-action prompt interfaces to avoid changing current behavior.
   */
  public interface AdvicePromptBuilder {

    default String buildSystemMessage() {
      return null;
    }

    String buildPrompt(GameContext context, HandActionLog actionLog, List<String> legalActions);
  }
}
