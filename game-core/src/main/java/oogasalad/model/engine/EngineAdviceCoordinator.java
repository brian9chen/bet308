package oogasalad.model.engine;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import oogasalad.model.advice.LLMAdviceEngine;
import oogasalad.model.advice.LLMAdviceEngine.AdvicePromptBuilder;
import oogasalad.model.advice.LLMAdviceResult;
import oogasalad.model.advice.LLMAdviceService;
import oogasalad.model.advice.LLMAdviceService.GameContextFactory;
import oogasalad.model.advice.poker.PokerAdvicePromptBuilder;
import oogasalad.model.advice.uno.UnoAdvicePromptBuilder;
import oogasalad.model.ai.AIPlayerHandler;
import oogasalad.model.ai.EnvConfig;
import oogasalad.model.ai.HandActionLog;
import oogasalad.model.ai.OpenAIClient;
import oogasalad.model.ai.poker.PokerGameContext;
import oogasalad.model.ai.uno.UnoGameContext;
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
    this.llmAdviceService = createLLMAdviceService(Objects.requireNonNull(definition, "definition"));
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

  private static LLMAdviceService createLLMAdviceService(GameDefinition definition) {
    if (!EnvConfig.isPresent("API_KEY")) {
      LOG.info("No API_KEY found — LLM advice service unavailable");
      return null;
    }
    GameMeta meta = definition.meta();
    AiProfile profile = meta != null ? meta.aiProfile() : AiProfile.NONE;
    if (profile == AiProfile.NONE) {
      LOG.info("Game has aiProfile=none — LLM advice not wired");
      return null;
    }
    try {
      AdvicePromptBuilder promptBuilder = adviceBuilderFor(profile);
      GameContextFactory contextFactory = contextFactoryFor(profile);

      OpenAIClient client = new OpenAIClient(EnvConfig.get("API_KEY"));
      LLMAdviceEngine engine = new LLMAdviceEngine(client, promptBuilder);
      return new LLMAdviceService(engine, contextFactory);
    } catch (Exception e) {
      LOG.warn("Failed to create LLM advice service: {}", e.getMessage());
      return null;
    }
  }

  private static AdvicePromptBuilder adviceBuilderFor(AiProfile profile) {
    return switch (profile) {
      case UNO -> new UnoAdvicePromptBuilder();
      case POKER -> new PokerAdvicePromptBuilder();
      case NONE -> throw new IllegalStateException("Cannot build advice for AiProfile.NONE");
    };
  }

  private static GameContextFactory contextFactoryFor(AiProfile profile) {
    return switch (profile) {
      case UNO -> UnoGameContext::fromGameState;
      case POKER -> PokerGameContext::fromGameState;
      case NONE -> throw new IllegalStateException("Cannot build context for AiProfile.NONE");
    };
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
