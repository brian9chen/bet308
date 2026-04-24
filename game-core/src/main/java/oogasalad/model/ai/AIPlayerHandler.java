package oogasalad.model.ai;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import oogasalad.env.EnvFile;
import oogasalad.model.ai.poker.PokerGameContext;
import oogasalad.model.ai.poker.PokerPromptBuilder;
import oogasalad.model.ai.uno.UnoFallbackEngine;
import oogasalad.model.ai.uno.UnoGameContext;
import oogasalad.model.ai.uno.UnoPromptBuilder;
import oogasalad.model.authoring.GameMeta;
import oogasalad.model.authoring.profile.AiProfile;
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
 *       {@link PromptBuilder} (requires {@code API_KEY} from {@link EnvFile} or the process env)
 *   <li>{@code "ai"} player type — uses the game-specific fallback engine (no network needed)
 * </ul>
 *
 * @author Brian Chen
 */
public class AIPlayerHandler {

  private static final Logger LOG = LogManager.getLogger(AIPlayerHandler.class);

  private final Map<AiProfile, AIDecisionEngine> fallbackEngines;
  private final Map<AiProfile, LLMDecisionEngine> llmEngines;
  private final HandActionLog actionLog = new HandActionLog();

  public AIPlayerHandler() {
    this.fallbackEngines = new EnumMap<>(AiProfile.class);
    AIDecisionEngine pokerFallback = new AlwaysCallEngine();
    AIDecisionEngine unoFallback = new UnoFallbackEngine();
    this.fallbackEngines.put(AiProfile.POKER, pokerFallback);
    this.fallbackEngines.put(AiProfile.UNO, unoFallback);
    this.llmEngines = createLLMEngines(pokerFallback, unoFallback);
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

    AiProfile profile = aiProfileOf(gameState);
    GameContext context = buildContext(profile, gameState, aiPlayerId);
    AIDecisionEngine fallback = selectFallback(profile);
    AIDecisionEngine engine = selectEngine(playerType, profile, fallback);

    LOG.info("AI '{}' (type={}, aiProfile={}) deciding from actions {} via {}",
        aiPlayerId, playerType, profile.id(), legalActions, engine.getClass().getSimpleName());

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

  private static AiProfile aiProfileOf(GameState gameState) {
    GameMeta meta = gameState.definition().meta();
    return meta != null ? meta.aiProfile() : AiProfile.NONE;
  }

  private GameContext buildContext(AiProfile profile, GameState gameState, String aiPlayerId) {
    return switch (profile) {
      case UNO -> UnoGameContext.fromGameState(gameState, aiPlayerId);
      case POKER, NONE -> PokerGameContext.fromGameState(gameState, aiPlayerId);
    };
  }

  private AIDecisionEngine selectFallback(AiProfile profile) {
    AIDecisionEngine engine = fallbackEngines.get(profile);
    return engine != null ? engine : fallbackEngines.get(AiProfile.POKER);
  }

  private AIDecisionEngine selectEngine(
      String playerType, AiProfile profile, AIDecisionEngine fallback) {
    if ("llm".equals(playerType)) {
      LLMDecisionEngine llm = llmEngines.get(profile);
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

  private Map<AiProfile, LLMDecisionEngine> createLLMEngines(
      AIDecisionEngine pokerFallback, AIDecisionEngine unoFallback) {
    if (!EnvFile.isPresent("API_KEY")) {
      LOG.info("No API_KEY found — LLM engines unavailable, will use fallbacks for 'llm' players");
      return Map.of();
    }
    try {
      String apiKey = EnvFile.get("API_KEY");
      OpenAIClient client = new OpenAIClient(apiKey);

      Map<AiProfile, LLMDecisionEngine> engines = new EnumMap<>(AiProfile.class);
      engines.put(AiProfile.POKER,
          new LLMDecisionEngine(new PokerPromptBuilder(), client, pokerFallback));
      engines.put(AiProfile.UNO,
          new LLMDecisionEngine(new UnoPromptBuilder(), client, unoFallback));

      LOG.info("LLM engines initialized for AI profiles: {}", engines.keySet());
      return engines;
    } catch (Exception e) {
      LOG.warn("Failed to create LLM engines, will use fallbacks: {}", e.getMessage());
      return Map.of();
    }
  }
}
