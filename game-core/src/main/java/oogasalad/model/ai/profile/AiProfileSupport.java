package oogasalad.model.ai.profile;

import oogasalad.model.advice.LLMAdviceEngine.AdvicePromptBuilder;
import oogasalad.model.advice.LLMAdviceService.GameContextFactory;
import oogasalad.model.ai.AIDecisionEngine;
import oogasalad.model.ai.GameContext;
import oogasalad.model.ai.llm.PromptBuilder;
import oogasalad.model.authoring.profile.AiProfile;
import oogasalad.model.runtime.GameState;

/**
 * Bundles all AI and advice wiring for one authored AI profile.
 *
 * @author Allen Yao
 */
public interface AiProfileSupport {

  /**
   * Returns the profile handled by this support object.
   *
   * @return AI profile
   */
  AiProfile profile();

  /**
   * Creates a player-scoped game context for AI decisions.
   *
   * @param gameState runtime game state
   * @param playerId acting AI player id
   * @return game-specific AI context
   */
  GameContext createContext(GameState gameState, String playerId);

  /**
   * Creates the deterministic fallback decision engine for this profile.
   *
   * @return fallback decision engine
   */
  AIDecisionEngine fallbackEngine();

  /**
   * Creates the LLM prompt builder for AI auto-decisions.
   *
   * @return profile-specific prompt builder
   */
  PromptBuilder promptBuilder();

  /**
   * Creates the prompt builder for human advice.
   *
   * @return profile-specific advice prompt builder
   */
  AdvicePromptBuilder advicePromptBuilder();

  /**
   * Creates the game-context factory used by human advice.
   *
   * @return profile-specific advice context factory
   */
  GameContextFactory adviceContextFactory();
}
