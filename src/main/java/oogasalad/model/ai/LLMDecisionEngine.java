package oogasalad.model.ai;

import java.util.List;
import java.util.Objects;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GameAction;

/**
 * AI decision engine backed by an LLM. Builds a prompt from the game context and action log,
 * sends it to an {@link LLMClient}, and parses the response into a legal {@link GameAction}.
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

  /**
   * @param promptBuilder game-specific prompt construction
   * @param client        LLM API client
   */
  public LLMDecisionEngine(PromptBuilder promptBuilder, LLMClient client) {
    this(promptBuilder, client, new AlwaysCallEngine());
  }

  /**
   * @param promptBuilder game-specific prompt construction
   * @param client        LLM API client
   * @param fallback      engine to use when the LLM fails or returns garbage
   */
  public LLMDecisionEngine(PromptBuilder promptBuilder, LLMClient client,
      AIDecisionEngine fallback) {
    this.promptBuilder = Objects.requireNonNull(promptBuilder, "promptBuilder");
    this.client = Objects.requireNonNull(client, "client");
    this.fallback = Objects.requireNonNull(fallback, "fallback");
  }

  @Override
  public GameAction decideAction(
      GameContext context, HandActionLog actionLog, List<ActionType> legalActions) {
    Objects.requireNonNull(context, "context");
    Objects.requireNonNull(legalActions, "legalActions");
    if (legalActions.isEmpty()) {
      throw new IllegalArgumentException("No legal actions available");
    }

    try {
      String prompt = promptBuilder.buildPrompt(context, actionLog, legalActions);
      LOG.debug("LLM prompt:\n{}", prompt);

      String response = client.complete(prompt);
      LOG.debug("LLM response: {}", response);

      return parseResponse(response, context.activePlayerId(), legalActions);
    } catch (Exception e) {
      LOG.warn("LLM decision failed, falling back: {}", e.getMessage());
      return fallback.decideAction(context, actionLog, legalActions);
    }
  }

  private GameAction parseResponse(
      String response, String playerId, List<ActionType> legalActions) {
    String cleaned = response.toUpperCase().trim();

    for (ActionType legal : legalActions) {
      if (cleaned.contains(legal.name())) {
        if (legal == ActionType.RAISE) {
          int amount = extractAmount(cleaned);
          if (amount > 0) {
            return GameAction.raise(playerId, amount);
          }
        }
        return GameAction.of(legal, playerId);
      }
    }

    LOG.warn("Could not parse LLM response '{}' into a legal action, falling back", response);
    return fallback.decideAction(null, null, legalActions);
  }

  private int extractAmount(String text) {
    StringBuilder digits = new StringBuilder();
    boolean foundRaise = false;
    for (char c : text.toCharArray()) {
      if (!foundRaise && Character.isLetter(c)) {
        if (text.toUpperCase().indexOf("RAISE") >= 0) {
          foundRaise = true;
        }
      }
      if (foundRaise && Character.isDigit(c)) {
        digits.append(c);
      }
    }
    try {
      return digits.isEmpty() ? 0 : Integer.parseInt(digits.toString());
    } catch (NumberFormatException e) {
      return 0;
    }
  }
}
