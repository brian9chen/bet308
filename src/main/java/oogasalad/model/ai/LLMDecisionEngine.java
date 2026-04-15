package oogasalad.model.ai;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * AI decision engine backed by an LLM. Builds a prompt from the game context and action log,
 * sends it to an {@link LLMClient}, and parses the response into a legal action string.
 *
 * <p>Falls back to {@link AlwaysCallEngine} if the LLM call fails or returns an unparseable
 * or illegal action.
 *
 * @author Brian Chen
 */
public class LLMDecisionEngine implements AIDecisionEngine {

  private static final Logger LOG = LogManager.getLogger(LLMDecisionEngine.class);

  private final PromptBuilder promptBuilder;
  private final LLMClient client;
  private final AIDecisionEngine fallback;

  public LLMDecisionEngine(PromptBuilder promptBuilder, LLMClient client) {
    this(promptBuilder, client, new AlwaysCallEngine());
  }

  public LLMDecisionEngine(PromptBuilder promptBuilder, LLMClient client,
      AIDecisionEngine fallback) {
    this.promptBuilder = Objects.requireNonNull(promptBuilder, "promptBuilder");
    this.client = Objects.requireNonNull(client, "client");
    this.fallback = Objects.requireNonNull(fallback, "fallback");
  }

  @Override
  public AIDecisionResult decideAction(
      GameContext context, HandActionLog actionLog, List<String> legalActions) {
    Objects.requireNonNull(context, "context");
    Objects.requireNonNull(legalActions, "legalActions");
    if (legalActions.isEmpty()) {
      throw new IllegalArgumentException("No legal actions available");
    }

    try {
      String systemMessage = promptBuilder.buildSystemMessage();
      String userPrompt = promptBuilder.buildPrompt(context, actionLog, legalActions);
      LOG.info("LLM deciding for player '{}' — legal actions: {}", context.activePlayerId(),
          legalActions);
      LOG.debug("System message ({} chars):\n{}",
          systemMessage == null ? 0 : systemMessage.length(), systemMessage);
      LOG.debug("User prompt ({} chars):\n{}", userPrompt.length(), userPrompt);

      String response = (systemMessage != null)
          ? client.complete(systemMessage, userPrompt)
          : client.complete(userPrompt);
      LOG.info("LLM raw response for '{}': '{}'", context.activePlayerId(), response);

      AIDecisionResult result = parseResponse(response, legalActions);
      LOG.info("LLM parsed action: '{}' for player '{}'", result.action(),
          context.activePlayerId());
      return result;
    } catch (Exception e) {
      LOG.warn("LLM decision failed for '{}', falling back to {}: {}",
          context.activePlayerId(), fallback.getClass().getSimpleName(), e.getMessage(), e);
      return fallback.decideAction(context, actionLog, legalActions);
    }
  }

  private AIDecisionResult parseResponse(String response, List<String> legalActions) {
    String cleaned = response.toLowerCase().trim();

    for (String legal : legalActions) {
      if (cleaned.contains(legal.toLowerCase())) {
        if ("raise".equalsIgnoreCase(legal)) {
          int amount = extractAmount(cleaned);
          if (amount > 0) {
            return AIDecisionResult.withData("raise", Map.of("raiseAmount", amount));
          }
        }
        return AIDecisionResult.of(legal);
      }
    }

    LOG.warn("Could not parse LLM response '{}' into a legal action, picking safe default",
        response);
    String safe = legalActions.contains("call") ? "call"
        : legalActions.contains("check") ? "check"
        : legalActions.getFirst();
    LOG.info("Defaulting to '{}'", safe);
    return AIDecisionResult.of(safe);
  }

  private int extractAmount(String text) {
    StringBuilder digits = new StringBuilder();
    boolean foundRaise = text.contains("raise");
    int startIdx = foundRaise ? text.indexOf("raise") + 5 : 0;
    for (int i = startIdx; i < text.length(); i++) {
      char c = text.charAt(i);
      if (Character.isDigit(c)) {
        digits.append(c);
      } else if (!digits.isEmpty()) {
        break;
      }
    }
    try {
      return digits.isEmpty() ? 0 : Integer.parseInt(digits.toString());
    } catch (NumberFormatException e) {
      return 0;
    }
  }
}
