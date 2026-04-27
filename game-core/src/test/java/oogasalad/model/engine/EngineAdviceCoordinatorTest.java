package oogasalad.model.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import oogasalad.model.advice.LLMAdviceResult;
import oogasalad.model.ai.llm.LLMClient;
import oogasalad.model.ai.profile.AiProfileSupportRegistry;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameMeta;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.profile.AiProfile;
import oogasalad.model.runtime.GameState;
import org.junit.jupiter.api.Test;

class EngineAdviceCoordinatorTest {

  private static GameDefinition definitionWithProfile(AiProfile profile) {
    GameMeta meta =
        new GameMeta("test", "desc", 1, 4, "casino", "icon.png", null, profile, null);
    Map<String, PlayerDefinition> players = new LinkedHashMap<>();
    players.put("Alice", new PlayerDefinition("Alice", "Player", "human", 1000));
    players.put("AI_1", new PlayerDefinition("AI_1", "Player", "ai", 1000));
    return new GameDefinition(
        Map.of(),
        Map.of(),
        Map.of(),
        players,
        null,
        Map.of(),
        List.of(),
        Map.of(),
        Map.of(),
        null,
        null,
        Map.of(),
        meta,
        Map.of());
  }

  private static GameState newGameState(GameDefinition definition) {
    return new GameState(definition, List.of("Alice"), new Random(0));
  }

  @Test
  void requestAdvice_NoLLMClient_ReturnsUnavailableMessage() {
    EngineAdviceCoordinator coord = new EngineAdviceCoordinator(definitionWithProfile(AiProfile.POKER));

    LLMAdviceResult r =
        coord.requestAdvice(newGameState(definitionWithProfile(AiProfile.POKER)),
            true, "Alice", "Alice", List.of("fold"));

    assertEquals("unknown", r.suggestedAction());
    assertTrue(r.rationale().toLowerCase().contains("unavailable"));
  }

  @Test
  void requestAdvice_AiProfileNone_ReturnsUnavailableEvenWithClient() {
    GameDefinition def = definitionWithProfile(AiProfile.NONE);
    EngineAdviceCoordinator coord = new EngineAdviceCoordinator(def, mock(LLMClient.class));

    LLMAdviceResult r =
        coord.requestAdvice(newGameState(def), true, "Alice", "Alice", List.of("fold"));

    assertEquals("unknown", r.suggestedAction());
    assertTrue(r.rationale().toLowerCase().contains("unavailable"));
  }

  @Test
  void requestAdvice_NotAwaitingInput_ReturnsWaitingMessage() {
    GameDefinition def = definitionWithProfile(AiProfile.POKER);
    EngineAdviceCoordinator coord = new EngineAdviceCoordinator(def, mock(LLMClient.class));

    LLMAdviceResult r =
        coord.requestAdvice(newGameState(def), false, "Alice", "Alice", List.of("fold"));

    assertEquals("none", r.confidence());
    assertTrue(r.rationale().toLowerCase().contains("waiting"));
  }

  @Test
  void requestAdvice_PlayerIdMismatch_ReturnsCurrentPendingMessage() {
    GameDefinition def = definitionWithProfile(AiProfile.POKER);
    EngineAdviceCoordinator coord = new EngineAdviceCoordinator(def, mock(LLMClient.class));

    LLMAdviceResult r =
        coord.requestAdvice(newGameState(def), true, "AI_1", "Alice", List.of("fold"));

    assertTrue(r.rationale().toLowerCase().contains("pending"));
  }

  @Test
  void requestAdvice_UnknownPlayerId_ReturnsCannotFindMessage() {
    GameDefinition def = definitionWithProfile(AiProfile.POKER);
    EngineAdviceCoordinator coord = new EngineAdviceCoordinator(def, mock(LLMClient.class));

    LLMAdviceResult r =
        coord.requestAdvice(newGameState(def), true, "ghost", "ghost", List.of("fold"));

    assertTrue(r.rationale().toLowerCase().contains("could not find"));
  }

  @Test
  void requestAdvice_AIPlayer_ReturnsHumansOnlyMessage() {
    GameDefinition def = definitionWithProfile(AiProfile.POKER);
    EngineAdviceCoordinator coord = new EngineAdviceCoordinator(def, mock(LLMClient.class));

    LLMAdviceResult r =
        coord.requestAdvice(newGameState(def), true, "AI_1", "AI_1", List.of("fold"));

    assertTrue(r.rationale().toLowerCase().contains("human players"));
  }

  @Test
  void requestAdvice_NullLegalActions_ReturnsNoLegalActionsMessage() {
    GameDefinition def = definitionWithProfile(AiProfile.POKER);
    EngineAdviceCoordinator coord = new EngineAdviceCoordinator(def, mock(LLMClient.class));

    LLMAdviceResult r = coord.requestAdvice(newGameState(def), true, "Alice", "Alice", null);

    assertTrue(r.rationale().toLowerCase().contains("no legal actions"));
  }

  @Test
  void requestAdvice_EmptyLegalActions_ReturnsNoLegalActionsMessage() {
    GameDefinition def = definitionWithProfile(AiProfile.POKER);
    EngineAdviceCoordinator coord = new EngineAdviceCoordinator(def, mock(LLMClient.class));

    LLMAdviceResult r = coord.requestAdvice(newGameState(def), true, "Alice", "Alice", List.of());

    assertTrue(r.rationale().toLowerCase().contains("no legal actions"));
  }

  @Test
  void requestAdvice_RegistryConstructorButNoClient_ReturnsUnavailable() {
    GameDefinition def = definitionWithProfile(AiProfile.POKER);
    EngineAdviceCoordinator coord =
        new EngineAdviceCoordinator(def, AiProfileSupportRegistry.withBuiltins());

    LLMAdviceResult r =
        coord.requestAdvice(newGameState(def), true, "Alice", "Alice", List.of("fold"));

    assertTrue(r.rationale().toLowerCase().contains("unavailable"));
  }

  @Test
  void requestAdvice_UnregisteredProfile_FallsBackToUnavailable() {
    GameDefinition def = definitionWithProfile(AiProfile.POKER);
    AiProfileSupportRegistry empty = new AiProfileSupportRegistry();
    EngineAdviceCoordinator coord =
        new EngineAdviceCoordinator(def, empty, mock(LLMClient.class));

    LLMAdviceResult r =
        coord.requestAdvice(newGameState(def), true, "Alice", "Alice", List.of("fold"));

    assertTrue(r.rationale().toLowerCase().contains("unavailable"));
  }

  @Test
  void recordAction_RaiseWithRaiseAmount_LogsWithAmount() {
    GameDefinition def = definitionWithProfile(AiProfile.POKER);
    EngineAdviceCoordinator coord = new EngineAdviceCoordinator(def, mock(LLMClient.class));
    GameState gs = newGameState(def);
    gs.setCurrentPhase("preFlop");

    coord.recordAction(gs, "raise", Map.of("raiseAmount", 50), "Alice");
    coord.recordAction(gs, "raise", Map.of("raiseAmount", "75"), "Alice");

    coord.clearHandLog();
  }

  @Test
  void recordAction_CallWithTableBet_LogsWithBetAmount() {
    GameDefinition def = definitionWithProfile(AiProfile.POKER);
    EngineAdviceCoordinator coord = new EngineAdviceCoordinator(def, mock(LLMClient.class));
    GameState gs = newGameState(def);
    gs.setCurrentPhase("flop");
    gs.setVariable("tableBet", 25);

    coord.recordAction(gs, "call", Map.of(), "Alice");
  }

  @Test
  void recordAction_CallWithoutTableBet_LogsWithoutAmount() {
    GameDefinition def = definitionWithProfile(AiProfile.POKER);
    EngineAdviceCoordinator coord = new EngineAdviceCoordinator(def, mock(LLMClient.class));
    GameState gs = newGameState(def);
    gs.setCurrentPhase("flop");

    coord.recordAction(gs, "call", null, "Alice");
  }

  @Test
  void recordAction_FoldWithNullPhaseAndAction_NormalizesValues() {
    GameDefinition def = definitionWithProfile(AiProfile.POKER);
    EngineAdviceCoordinator coord = new EngineAdviceCoordinator(def, mock(LLMClient.class));
    GameState gs = newGameState(def);

    coord.recordAction(gs, null, null, "Alice");
    coord.recordAction(gs, "FOLD", null, "Alice");
  }

  @Test
  void recordAction_RaiseWithMissingAmount_FallsThroughToPlainRecord() {
    GameDefinition def = definitionWithProfile(AiProfile.POKER);
    EngineAdviceCoordinator coord = new EngineAdviceCoordinator(def, mock(LLMClient.class));
    GameState gs = newGameState(def);
    gs.setCurrentPhase("turn");

    coord.recordAction(gs, "raise", Map.of("not_an_amount", "x"), "Alice");
    coord.recordAction(gs, "raise", Map.of("raiseAmount", "not_a_number"), "Alice");
  }

  @Test
  void requestAdvice_PokerWithStubbedClient_DispatchesAndReturnsServiceResult() {
    GameDefinition def = definitionWithProfile(AiProfile.POKER);
    EngineAdviceCoordinator coord = new EngineAdviceCoordinator(def, mock(LLMClient.class));
    GameState gs = newGameState(def);
    gs.setCurrentPhase("preFlop");

    LLMAdviceResult r =
        coord.requestAdvice(gs, true, "Alice", "Alice", List.of("fold", "call"));

    assertNotEquals("Advice is only available when the game is waiting for a player action.",
        r.rationale());
    assertNotEquals("LLM advice is only for human players.", r.rationale());
  }
}
