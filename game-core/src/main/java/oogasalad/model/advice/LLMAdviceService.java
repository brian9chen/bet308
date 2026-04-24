package oogasalad.model.advice;

import java.util.List;
import java.util.Objects;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.HandActionLog;
import oogasalad.model.runtime.GameState;

/**
 * Application-facing service for human LLM advice requests.
 *
 * <p>Orchestrates context creation and delegates model interaction to {@link LLMAdviceEngine}.
 *
 * @author Carrie Hang
 */
public class LLMAdviceService {

  private final LLMAdviceEngine adviceEngine;
  private final GameContextFactory contextFactory;

  public LLMAdviceService(LLMAdviceEngine adviceEngine, GameContextFactory contextFactory) {
    this.adviceEngine = Objects.requireNonNull(adviceEngine, "adviceEngine");
    this.contextFactory = Objects.requireNonNull(contextFactory, "contextFactory");
  }

  /**
   * Advice entrypoint for callers that currently hold a full game state.
   */
  public LLMAdviceResult getAdvice(
      GameState gameState, String playerId, HandActionLog actionLog, List<String> legalActions) {
    Objects.requireNonNull(gameState, "gameState");
    Objects.requireNonNull(playerId, "playerId");
    GameContext context = contextFactory.create(gameState, playerId);
    return getAdvice(context, actionLog, legalActions);
  }

  /**
   * Advice entrypoint for callers that already have a player-specific context.
   */
  public LLMAdviceResult getAdvice(
      GameContext context, HandActionLog actionLog, List<String> legalActions) {
    Objects.requireNonNull(context, "context");
    Objects.requireNonNull(legalActions, "legalActions");
    return adviceEngine.advise(context, actionLog, legalActions);
  }

  /**
   * Factory contract for creating a player-scoped context from runtime state.
   */
  @FunctionalInterface
  public interface GameContextFactory {

    GameContext create(GameState gameState, String playerId);
  }
}
