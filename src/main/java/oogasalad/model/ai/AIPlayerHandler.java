package oogasalad.model.ai;

import java.util.List;
import java.util.Objects;
import oogasalad.model.ai.poker.PokerGameContext;
import oogasalad.model.ai.poker.PokerPromptBuilder;
import oogasalad.model.runtime.GameState;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Orchestrates AI decision-making within the data-driven game engine. When the interpreter
 * pauses at an {@code askAction} for a non-human player, this handler builds a
 * {@link GameContext}, invokes the appropriate {@link AIDecisionEngine}, and returns
 * an {@link AIDecisionResult} ready to feed back into the engine.
 *
 * <p>Engine selection:
 * <ul>
 *   <li>{@code "llm"} player type — uses {@link LLMDecisionEngine} backed by an OpenAI client
 *       (requires {@code OPENAI_API_KEY} in env or {@code .env} file)
 *   <li>{@code "ai"} player type — uses {@link AlwaysCallEngine} (no network needed)
 * </ul>
 *
 * @author Brian Chen
 */
public class AIPlayerHandler {

  private static final Logger LOG = LogManager.getLogger(AIPlayerHandler.class);

  private final AIDecisionEngine llmEngine;
  private final AIDecisionEngine fallbackEngine;
  private final HandActionLog actionLog = new HandActionLog();

  public AIPlayerHandler() {
    this.fallbackEngine = new AlwaysCallEngine();
    this.llmEngine = createLLMEngine();
  }

  /**
   * Decides an action for an AI player given the current game state and allowed actions.
   *
   * @param gameState    the live game state
   * @param aiPlayerId   the AI player who needs to act
   * @param legalActions the action name strings from the askAction step
   * @param playerType   the player's type string ("ai" or "llm")
   * @return the AI's chosen action and any associated data
   */
  public AIDecisionResult decide(
      GameState gameState, String aiPlayerId, List<String> legalActions, String playerType) {
    Objects.requireNonNull(gameState, "gameState");
    Objects.requireNonNull(aiPlayerId, "aiPlayerId");
    Objects.requireNonNull(legalActions, "legalActions");

    GameContext context = buildContext(gameState, aiPlayerId);
    AIDecisionEngine engine = "llm".equals(playerType) && llmEngine != null
        ? llmEngine : fallbackEngine;

    LOG.info("AI '{}' (type={}) deciding from actions {} via {}",
        aiPlayerId, playerType, legalActions, engine.getClass().getSimpleName());

    AIDecisionResult result = engine.decideAction(context, actionLog, legalActions);

    LOG.info("AI '{}' chose: '{}' data={}", aiPlayerId, result.action(), result.actionData());
    logAction(aiPlayerId, result, gameState.currentPhase());
    return result;
  }

  /**
   * Records a human player's action into the hand log so AI has full history context.
   */
  public void recordHumanAction(String playerId, String action, String phase) {
    actionLog.record(playerId, action, phase);
  }

  /**
   * Records a human player's action with amount into the hand log.
   */
  public void recordHumanAction(String playerId, String action, int amount, String phase) {
    actionLog.record(playerId, action, amount, phase);
  }

  /** Resets the per-hand action log. Call at the start of each new hand/round. */
  public void resetHandLog() {
    actionLog.clear();
  }

  /**
   * @return true if the given player type should be handled by the AI system
   */
  public static boolean isAIPlayer(String playerType) {
    return "ai".equals(playerType) || "llm".equals(playerType);
  }

  private GameContext buildContext(GameState gameState, String aiPlayerId) {
    String gameName = gameState.definition().meta() != null
        ? gameState.definition().meta().name() : "";
    if (gameName.toLowerCase().contains("poker") || gameName.toLowerCase().contains("hold'em")) {
      return PokerGameContext.fromGameState(gameState, aiPlayerId);
    }
    return PokerGameContext.fromGameState(gameState, aiPlayerId);
  }

  private void logAction(String playerId, AIDecisionResult result, String phase) {
    Object amt = result.actionData().get("raiseAmount");
    if (amt instanceof Number n) {
      actionLog.record(playerId, result.action(), n.intValue(), phase);
    } else {
      actionLog.record(playerId, result.action(), phase);
    }
  }

  private AIDecisionEngine createLLMEngine() {
    if (!EnvConfig.isPresent("API_KEY")) {
      LOG.info("No API_KEY found — LLM engine unavailable, will use fallback for 'llm' players");
      return null;
    }
    try {
      String apiKey = EnvConfig.get("API_KEY");
      OpenAIClient client = new OpenAIClient(apiKey);
      PokerPromptBuilder promptBuilder = new PokerPromptBuilder();
      LOG.info("LLM engine initialized successfully");
      return new LLMDecisionEngine(promptBuilder, client, fallbackEngine);
    } catch (Exception e) {
      LOG.warn("Failed to create LLM engine, will use fallback: {}", e.getMessage());
      return null;
    }
  }
}
