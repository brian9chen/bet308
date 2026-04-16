package oogasalad.model.ai;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import oogasalad.model.ai.poker.PokerGameContext;
import oogasalad.model.ai.poker.PokerPromptBuilder;
import oogasalad.model.ai.uno.UnoFallbackEngine;
import oogasalad.model.ai.uno.UnoGameContext;
import oogasalad.model.ai.uno.UnoPromptBuilder;
import oogasalad.model.runtime.GameState;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Orchestrates AI decision-making within the data-driven game engine. When the interpreter
 * pauses at an {@code askAction} for a non-human player, this handler builds a
 * {@link GameContext}, invokes the appropriate {@link AIDecisionEngine}, and returns
 * an {@link AIDecisionResult} ready to feed back into the engine.
 *
 * <p>Supports multiple game types (poker, UNO, etc.) by routing to game-specific context
 * builders, fallback engines, and LLM prompt builders based on the game definition name.
 *
 * <p>Engine selection:
 * <ul>
 *   <li>{@code "llm"} player type — uses {@link LLMDecisionEngine} with game-specific
 *       {@link PromptBuilder} (requires {@code API_KEY} in env or {@code .env} file)
 *   <li>{@code "ai"} player type — uses the game-specific fallback engine (no network needed)
 * </ul>
 *
 * @author Brian Chen
 */
public class AIPlayerHandler {

  private static final Logger LOG = LogManager.getLogger(AIPlayerHandler.class);

  private final AIDecisionEngine pokerFallback;
  private final AIDecisionEngine unoFallback;
  private final Map<String, LLMDecisionEngine> llmEngines;
  private final HandActionLog actionLog = new HandActionLog();

  public AIPlayerHandler() {
    this.pokerFallback = new AlwaysCallEngine();
    this.unoFallback = new UnoFallbackEngine();
    this.llmEngines = createLLMEngines();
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
    String gameType = context.gameType();
    AIDecisionEngine fallback = selectFallback(gameType);
    AIDecisionEngine engine = selectEngine(playerType, gameType, fallback);

    LOG.info("AI '{}' (type={}, game={}) deciding from actions {} via {}",
        aiPlayerId, playerType, gameType, legalActions, engine.getClass().getSimpleName());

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
    String lower = gameName.toLowerCase();
    if (lower.contains("uno")) {
      return UnoGameContext.fromGameState(gameState, aiPlayerId);
    }
    return PokerGameContext.fromGameState(gameState, aiPlayerId);
  }

  private AIDecisionEngine selectFallback(String gameType) {
    return "uno".equals(gameType) ? unoFallback : pokerFallback;
  }

  private AIDecisionEngine selectEngine(
      String playerType, String gameType, AIDecisionEngine fallback) {
    if ("llm".equals(playerType)) {
      LLMDecisionEngine llm = llmEngines.get(gameType);
      if (llm != null) {
        return llm;
      }
    }
    return fallback;
  }

  private void logAction(String playerId, AIDecisionResult result, String phase) {
    Object amt = result.actionData().get("raiseAmount");
    if (amt instanceof Number n) {
      actionLog.record(playerId, result.action(), n.intValue(), phase);
    } else {
      actionLog.record(playerId, result.action(), phase);
    }
  }

  private Map<String, LLMDecisionEngine> createLLMEngines() {
    if (!EnvConfig.isPresent("API_KEY")) {
      LOG.info("No API_KEY found — LLM engines unavailable, will use fallbacks for 'llm' players");
      return Map.of();
    }
    try {
      String apiKey = EnvConfig.get("API_KEY");
      OpenAIClient client = new OpenAIClient(apiKey);

      Map<String, LLMDecisionEngine> engines = new HashMap<>();
      engines.put("poker",
          new LLMDecisionEngine(new PokerPromptBuilder(), client, pokerFallback));
      engines.put("uno",
          new LLMDecisionEngine(new UnoPromptBuilder(), client, unoFallback));

      LOG.info("LLM engines initialized for game types: {}", engines.keySet());
      return engines;
    } catch (Exception e) {
      LOG.warn("Failed to create LLM engines, will use fallbacks: {}", e.getMessage());
      return Map.of();
    }
  }
}
