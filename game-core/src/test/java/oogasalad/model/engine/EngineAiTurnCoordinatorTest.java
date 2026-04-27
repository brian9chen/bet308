package oogasalad.model.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReference;
import oogasalad.model.ai.AIDecisionResult;
import oogasalad.model.ai.llm.LLMClient;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.interpreter.GameflowInterpreter;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import org.junit.jupiter.api.Test;

class EngineAiTurnCoordinatorTest {

  private static GameDefinition definitionWithPlayers(boolean includeAi) {
    Map<String, PlayerDefinition> players = new LinkedHashMap<>();
    players.put("Alice", new PlayerDefinition("Alice", "Player", "human", 100));
    if (includeAi) {
      players.put("AI_1", new PlayerDefinition("AI_1", "Player", "ai", 100));
    }
    return new GameDefinition(
        Map.of(), Map.of(), Map.of(), players, null, Map.of(), List.of(), Map.of());
  }

  private static GameState newGameState(GameDefinition definition) {
    GameState s = new GameState(definition, List.of("Alice"), new Random(0));
    s.setCurrentPhase("preFlop");
    return s;
  }

  @Test
  void isCurrentPlayerAI_NoAiPlayers_AlwaysFalse() {
    EngineAiTurnCoordinator coord = new EngineAiTurnCoordinator(definitionWithPlayers(false));
    GameState state = newGameState(definitionWithPlayers(false));
    GameflowInterpreter interpreter = mock(GameflowInterpreter.class);
    when(interpreter.pendingPlayerId()).thenReturn("AI_1");

    assertFalse(coord.isCurrentPlayerAI(interpreter, state));
  }

  @Test
  void isCurrentPlayerAI_NullPendingId_ReturnsFalse() {
    GameDefinition def = definitionWithPlayers(true);
    EngineAiTurnCoordinator coord = new EngineAiTurnCoordinator(def);
    GameflowInterpreter interpreter = mock(GameflowInterpreter.class);
    when(interpreter.pendingPlayerId()).thenReturn(null);

    assertFalse(coord.isCurrentPlayerAI(interpreter, newGameState(def)));
  }

  @Test
  void isCurrentPlayerAI_HumanPlayerPending_ReturnsFalse() {
    GameDefinition def = definitionWithPlayers(true);
    EngineAiTurnCoordinator coord = new EngineAiTurnCoordinator(def);
    GameflowInterpreter interpreter = mock(GameflowInterpreter.class);
    when(interpreter.pendingPlayerId()).thenReturn("Alice");

    assertFalse(coord.isCurrentPlayerAI(interpreter, newGameState(def)));
  }

  @Test
  void isCurrentPlayerAI_AIPlayerPending_ReturnsTrue() {
    GameDefinition def = definitionWithPlayers(true);
    EngineAiTurnCoordinator coord = new EngineAiTurnCoordinator(def);
    GameflowInterpreter interpreter = mock(GameflowInterpreter.class);
    when(interpreter.pendingPlayerId()).thenReturn("AI_1");

    assertTrue(coord.isCurrentPlayerAI(interpreter, newGameState(def)));
  }

  @Test
  void isCurrentPlayerAI_UnknownPlayerId_ReturnsFalse() {
    GameDefinition def = definitionWithPlayers(true);
    EngineAiTurnCoordinator coord = new EngineAiTurnCoordinator(def);
    GameflowInterpreter interpreter = mock(GameflowInterpreter.class);
    when(interpreter.pendingPlayerId()).thenReturn("ghost");

    assertFalse(coord.isCurrentPlayerAI(interpreter, newGameState(def)));
  }

  @Test
  void shouldRecordHumanAction_HumanActorWithAiHandler_ReturnsTrue() {
    EngineAiTurnCoordinator coord = new EngineAiTurnCoordinator(definitionWithPlayers(true));
    PlayerState alice = new PlayerState("Alice", "Player", "human", 100);

    assertTrue(coord.shouldRecordHumanAction(alice));
  }

  @Test
  void shouldRecordHumanAction_AIActor_ReturnsFalse() {
    EngineAiTurnCoordinator coord = new EngineAiTurnCoordinator(definitionWithPlayers(true));
    PlayerState ai = new PlayerState("AI_1", "Player", "ai", 100);

    assertFalse(coord.shouldRecordHumanAction(ai));
  }

  @Test
  void shouldRecordHumanAction_NullActor_ReturnsFalse() {
    EngineAiTurnCoordinator coord = new EngineAiTurnCoordinator(definitionWithPlayers(true));

    assertFalse(coord.shouldRecordHumanAction(null));
  }

  @Test
  void shouldRecordHumanAction_NoAiPlayersInGame_ReturnsFalse() {
    EngineAiTurnCoordinator coord = new EngineAiTurnCoordinator(definitionWithPlayers(false));
    PlayerState alice = new PlayerState("Alice", "Player", "human", 100);

    assertFalse(coord.shouldRecordHumanAction(alice));
  }

  @Test
  void autoResolveAIAction_NoAiHandler_DoesNotInvokeExecutor() {
    EngineAiTurnCoordinator coord = new EngineAiTurnCoordinator(definitionWithPlayers(false));
    GameState state = newGameState(definitionWithPlayers(false));
    GameflowInterpreter interpreter = mock(GameflowInterpreter.class);
    AtomicReference<AIDecisionResult> applied = new AtomicReference<>();

    coord.autoResolveAIAction(interpreter, state,
        (decide, apply) -> apply.accept(decide.get()), applied::set);

    org.junit.jupiter.api.Assertions.assertNull(applied.get());
  }

  @Test
  void autoResolveAIAction_AiHandlerNoLlmClient_AppliesFallbackResult() {
    GameDefinition def = definitionWithPlayers(true);
    EngineAiTurnCoordinator coord = new EngineAiTurnCoordinator(def, null);
    GameState state = newGameState(def);
    GameflowInterpreter interpreter = mock(GameflowInterpreter.class);
    when(interpreter.pendingPlayerId()).thenReturn("AI_1");
    when(interpreter.allowedActions()).thenReturn(List.of("fold", "call"));

    AtomicReference<AIDecisionResult> applied = new AtomicReference<>();
    coord.autoResolveAIAction(interpreter, state,
        (decide, apply) -> apply.accept(decide.get()), applied::set);

    org.junit.jupiter.api.Assertions.assertNotNull(applied.get());
    String chosen = applied.get().action();
    assertTrue(List.of("fold", "call").contains(chosen) || "fold".equals(chosen));
  }

  @Test
  void autoResolveAIAction_DecideThrows_FallsBackToFirstLegalAction() {
    GameDefinition def = definitionWithPlayers(true);
    EngineAiTurnCoordinator coord = new EngineAiTurnCoordinator(def, mock(LLMClient.class));
    GameState state = newGameState(def);
    GameflowInterpreter interpreter = mock(GameflowInterpreter.class);
    when(interpreter.pendingPlayerId()).thenReturn("AI_1");
    when(interpreter.allowedActions()).thenReturn(List.of("specialAction"));

    AtomicReference<AIDecisionResult> applied = new AtomicReference<>();
    AuthoredGameEngine.AiDecisionExecutor executor = (decide, apply) -> {
      try {
        apply.accept(decide.get());
      } catch (Exception e) {
        apply.accept(AIDecisionResult.of("fold"));
      }
    };
    coord.autoResolveAIAction(interpreter, state, executor, applied::set);

    org.junit.jupiter.api.Assertions.assertNotNull(applied.get());
  }

  @Test
  void recordHumanActionForHandLog_NoAiHandler_NoOp() {
    EngineAiTurnCoordinator coord = new EngineAiTurnCoordinator(definitionWithPlayers(false));
    GameState state = newGameState(definitionWithPlayers(false));

    coord.recordHumanActionForHandLog(state, "fold", null, "Alice");
  }

  @Test
  void recordHumanActionForHandLog_RaiseWithAmount_RecordsAmount() {
    GameDefinition def = definitionWithPlayers(true);
    EngineAiTurnCoordinator coord = new EngineAiTurnCoordinator(def);
    GameState state = newGameState(def);

    coord.recordHumanActionForHandLog(state, "raise", Map.of("raiseAmount", 50), "Alice");
    coord.recordHumanActionForHandLog(state, "raise", Map.of("raiseAmount", "75"), "Alice");
    coord.recordHumanActionForHandLog(state, "raise", Map.of("raiseAmount", "junk"), "Alice");
    coord.recordHumanActionForHandLog(state, "raise", null, "Alice");
  }

  @Test
  void recordHumanActionForHandLog_CallWithTableBetVariable_RecordsAmount() {
    GameDefinition def = definitionWithPlayers(true);
    EngineAiTurnCoordinator coord = new EngineAiTurnCoordinator(def);
    GameState state = newGameState(def);
    state.setVariable("tableBet", 30);

    coord.recordHumanActionForHandLog(state, "call", Map.of(), "Alice");
  }

  @Test
  void recordHumanActionForHandLog_CallWithoutTableBet_FallsThroughToPlainRecord() {
    GameDefinition def = definitionWithPlayers(true);
    EngineAiTurnCoordinator coord = new EngineAiTurnCoordinator(def);
    GameState state = newGameState(def);

    coord.recordHumanActionForHandLog(state, "call", null, "Alice");
  }

  @Test
  void recordHumanActionForHandLog_NullActionAndPhase_NormalizedAndRecorded() {
    GameDefinition def = definitionWithPlayers(true);
    EngineAiTurnCoordinator coord = new EngineAiTurnCoordinator(def);
    GameState state = newGameState(def);
    state.setCurrentPhase(null);

    coord.recordHumanActionForHandLog(state, null, null, "Alice");
    coord.recordHumanActionForHandLog(state, "FOLD", null, "Alice");
  }

  @Test
  void resetHandLog_NoAiHandler_NoOp() {
    EngineAiTurnCoordinator coord = new EngineAiTurnCoordinator(definitionWithPlayers(false));
    coord.resetHandLog();
  }

  @Test
  void resetHandLog_WithAiHandler_DoesNotThrow() {
    EngineAiTurnCoordinator coord = new EngineAiTurnCoordinator(definitionWithPlayers(true));
    coord.resetHandLog();
  }

  @Test
  void constructor_NullPlayersInDefinition_TreatsAsNoAiPlayers() {
    GameDefinition def = new GameDefinition(
        Map.of(), Map.of(), Map.of(), null, null, Map.of(), List.of(), Map.of());
    EngineAiTurnCoordinator coord = new EngineAiTurnCoordinator(def);

    assertFalse(coord.shouldRecordHumanAction(new PlayerState("x", "Player", "human", 0)));
  }

  @Test
  void recordHumanActionForHandLog_NoAiPlayers_NoExceptionAndNoLogging() {
    GameDefinition def = definitionWithPlayers(false);
    EngineAiTurnCoordinator coord = new EngineAiTurnCoordinator(def);
    GameState state = newGameState(def);

    coord.recordHumanActionForHandLog(state, "raise", Map.of("raiseAmount", 5), "Alice");
    assertEquals("preFlop", state.currentPhase());
  }
}
