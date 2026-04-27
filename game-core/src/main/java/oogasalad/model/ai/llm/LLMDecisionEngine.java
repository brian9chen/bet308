package oogasalad.model.ai.llm;

import java.util.List;
import java.util.Objects;
import oogasalad.model.ai.AIDecisionEngine;
import oogasalad.model.ai.AIDecisionResult;
import oogasalad.model.ai.AlwaysCallEngine;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;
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

      AIDecisionResult result = promptBuilder.parseResponse(response, legalActions);
      if (result == null) {
        LOG.warn("Could not parse LLM response '{}' into a legal action, picking safe default",
            response);
        result = safeFallback(legalActions);
      }
      LOG.info("LLM parsed action: '{}' for player '{}'", result.action(),
          context.activePlayerId());
      return result;
    } catch (Exception e) {
      LOG.warn("LLM decision failed for '{}', falling back to {}: {}",
          context.activePlayerId(), fallback.getClass().getSimpleName(), e.getMessage(), e);
      return fallback.decideAction(context, actionLog, legalActions);
    }
  }

  private AIDecisionResult safeFallback(List<String> legalActions) {
    String safe = legalActions.contains("call") ? "call"
        : legalActions.contains("check") ? "check"
        : legalActions.contains("drawCard") ? "drawCard"
        : legalActions.getFirst();
    LOG.info("Defaulting to '{}'", safe);
    return AIDecisionResult.of(safe);
  }
}
