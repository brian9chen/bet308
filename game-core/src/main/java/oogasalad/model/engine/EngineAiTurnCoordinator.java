package oogasalad.model.engine;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import oogasalad.model.ai.AIDecisionResult;
import oogasalad.model.ai.AIPlayerHandler;
import oogasalad.model.ai.llm.LLMClient;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.interpreter.GameflowInterpreter;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Encapsulates AI turn resolution and AI hand-log recording for authored games.
 *
 * @author Allen Yao
 */
final class EngineAiTurnCoordinator {

  private static final Logger LOG = LogManager.getLogger(EngineAiTurnCoordinator.class);

  private final AIPlayerHandler aiHandler;

  EngineAiTurnCoordinator(GameDefinition definition) {
    this(definition, null);
  }

  EngineAiTurnCoordinator(GameDefinition definition, LLMClient llmClient) {
    this.aiHandler = hasAnyAIPlayers(definition) ? new AIPlayerHandler(llmClient) : null;
  }

  boolean isCurrentPlayerAI(GameflowInterpreter interpreter, GameState gameState) {
    if (aiHandler == null) {
      return false;
    }
    String playerId = interpreter.pendingPlayerId();
    if (playerId == null) {
      return false;
    }
    PlayerState ps = gameState.players().get(playerId);
    return ps != null && AIPlayerHandler.isAIPlayer(ps.type());
  }

  boolean shouldRecordHumanAction(PlayerState actor) {
    return aiHandler != null && actor != null && !AIPlayerHandler.isAIPlayer(actor.type());
  }

  void autoResolveAIAction(
      GameflowInterpreter interpreter,
      GameState gameState,
      AuthoredGameEngine.AiDecisionExecutor decisionExecutor,
      Consumer<AIDecisionResult> applyDecision) {
    if (aiHandler == null) {
      return;
    }
    String playerId = interpreter.pendingPlayerId();
    PlayerState ps = gameState.player(playerId);
    List<String> legalActions = interpreter.allowedActions();

    LOG.info("Auto-resolving AI action for '{}' (type={}) from {}", playerId, ps.type(),
        legalActions);
    Supplier<AIDecisionResult> decide = () -> {
      try {
        return aiHandler.decide(gameState, playerId, legalActions, ps.type());
      } catch (Exception e) {
        LOG.error("AI decision failed unexpectedly for '{}'", playerId, e);
        String fallback = legalActions.isEmpty() ? "fold" : legalActions.getFirst();
        return AIDecisionResult.of(fallback);
      }
    };
    decisionExecutor.execute(decide, applyDecision);
  }

  void recordHumanActionForHandLog(
      GameState gameState, String action, Map<String, Object> data, String playerId) {
    if (aiHandler == null) {
      return;
    }
    String phase = gameState.currentPhase();
    if (phase == null) {
      phase = "unknown";
    }
    String normalized = action == null ? "" : action.toLowerCase();

    if ("raise".equals(normalized)) {
      Integer raiseTo = extractInt(data, "raiseAmount");
      if (raiseTo != null) {
        aiHandler.recordHumanAction(playerId, normalized, raiseTo, phase);
        return;
      }
    }
    if ("call".equals(normalized)) {
      Integer tableBet = extractInt(gameState.getVariable("tableBet"), null);
      if (tableBet != null) {
        aiHandler.recordHumanAction(playerId, normalized, tableBet, phase);
        return;
      }
    }
    aiHandler.recordHumanAction(playerId, normalized, phase);
  }

  void resetHandLog() {
    if (aiHandler != null) {
      aiHandler.resetHandLog();
    }
  }

  private static boolean hasAnyAIPlayers(GameDefinition definition) {
    if (definition.players() == null) {
      return false;
    }
    return definition.players().values().stream()
        .anyMatch(pd -> AIPlayerHandler.isAIPlayer(pd.type()));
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
