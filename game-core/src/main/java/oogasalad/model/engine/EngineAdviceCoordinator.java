package oogasalad.model.engine;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import oogasalad.model.advice.LLMAdviceEngine;
import oogasalad.model.advice.LLMAdviceResult;
import oogasalad.model.advice.LLMAdviceService;
import oogasalad.model.ai.AIPlayerHandler;
import oogasalad.model.ai.profile.AiProfileSupport;
import oogasalad.model.ai.profile.AiProfileSupportRegistry;
import oogasalad.model.ai.HandActionLog;
import oogasalad.model.ai.llm.LLMClient;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameMeta;
import oogasalad.model.authoring.profile.AiProfile;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Encapsulates LLM-advice lifecycle and advice hand-history logging for authored games.
 *
 * @author Allen Yao
 */
final class EngineAdviceCoordinator {

  private static final Logger LOG = LogManager.getLogger(EngineAdviceCoordinator.class);

  private final HandActionLog adviceActionLog = new HandActionLog();
  private final LLMAdviceService llmAdviceService;

  EngineAdviceCoordinator(GameDefinition definition) {
    this(definition, AiProfileSupportRegistry.withBuiltins(), null);
  }

  EngineAdviceCoordinator(GameDefinition definition, LLMClient llmClient) {
    this(definition, AiProfileSupportRegistry.withBuiltins(), llmClient);
  }

  EngineAdviceCoordinator(GameDefinition definition, AiProfileSupportRegistry supportRegistry) {
    this(definition, supportRegistry, null);
  }

  EngineAdviceCoordinator(
      GameDefinition definition, AiProfileSupportRegistry supportRegistry, LLMClient llmClient) {
    this.llmAdviceService = createLLMAdviceService(
        Objects.requireNonNull(definition, "definition"),
        Objects.requireNonNull(supportRegistry, "supportRegistry"),
        llmClient);
  }

  LLMAdviceResult requestAdvice(
      GameState gameState,
      boolean awaitingInput,
      String pendingPlayerId,
      String playerId,
      List<String> legalActions) {
    if (llmAdviceService == null) {
      return LLMAdviceResult.unavailable(
          "LLM advice is unavailable. Please verify API configuration.", null);
    }
    if (!awaitingInput) {
      return LLMAdviceResult.unavailable(
          "Advice is only available when the game is waiting for a player action.", null);
    }
    if (!Objects.equals(playerId, pendingPlayerId)) {
      return LLMAdviceResult.unavailable(
          "Advice is only available for the current pending player.", null);
    }
    PlayerState ps = gameState.players().get(playerId);
    if (ps == null) {
      return LLMAdviceResult.unavailable("Could not find player for advice request.", null);
    }
    if (AIPlayerHandler.isAIPlayer(ps.type())) {
      return LLMAdviceResult.unavailable("LLM advice is only for human players.", null);
    }
    if (legalActions == null || legalActions.isEmpty()) {
      return LLMAdviceResult.unavailable("No legal actions available for advice.", null);
    }
    return llmAdviceService.getAdvice(gameState, playerId, adviceActionLog, legalActions);
  }

  void recordAction(GameState gameState, String action, Map<String, Object> data, String playerId) {
    String phase = gameState.currentPhase();
    if (phase == null) {
      phase = "unknown";
    }
    String normalized = action == null ? "" : action.toLowerCase();

    if ("raise".equals(normalized)) {
      Integer raiseTo = extractInt(data, "raiseAmount");
      if (raiseTo != null) {
        adviceActionLog.record(playerId, normalized, raiseTo, phase);
        return;
      }
    }
    if ("call".equals(normalized)) {
      Integer tableBet = extractInt(gameState.getVariable("tableBet"), null);
      if (tableBet != null) {
        adviceActionLog.record(playerId, normalized, tableBet, phase);
        return;
      }
    }
    adviceActionLog.record(playerId, normalized, phase);
  }

  void clearHandLog() {
    adviceActionLog.clear();
  }

  private static LLMAdviceService createLLMAdviceService(
      GameDefinition definition, AiProfileSupportRegistry supportRegistry, LLMClient llmClient) {
    if (llmClient == null) {
      LOG.info("No LLM client provided — LLM advice service unavailable");
      return null;
    }
    GameMeta meta = definition.meta();
    AiProfile profile = meta != null ? meta.aiProfile() : AiProfile.NONE;
    if (profile == AiProfile.NONE) {
      LOG.info("Game has aiProfile=none — LLM advice not wired");
      return null;
    }
    try {
      AiProfileSupport support = supportRegistry.require(profile);

      LLMAdviceEngine engine = new LLMAdviceEngine(llmClient, support.advicePromptBuilder());
      return new LLMAdviceService(engine, support.adviceContextFactory());
    } catch (Exception e) {
      LOG.warn("Failed to create LLM advice service: {}", e.getMessage());
      return null;
    }
  }

  private static Integer extractInt(Map<String, Object> data, String key) {
    if (data == null || key == null) {
      return null;
    }
    return extractInt(data.get(key), null);
  }

  private static Integer extractInt(Object value, Integer fallback) {
    if (value instanceof Number n) {
      return n.intValue();
    }
    if (value instanceof String s) {
      try {
        return (int) Double.parseDouble(s);
      } catch (NumberFormatException e) {
        return fallback;
      }
    }
    return fallback;
  }
}
