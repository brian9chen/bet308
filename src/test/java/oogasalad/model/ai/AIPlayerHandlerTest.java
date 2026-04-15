package oogasalad.model.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameMeta;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import org.junit.jupiter.api.Test;

/**
 * @author Brian Chen
 */
class AIPlayerHandlerTest {

  @Test
  void isAIPlayer_detectsTypes() {
    assertTrue(AIPlayerHandler.isAIPlayer("ai"));
    assertTrue(AIPlayerHandler.isAIPlayer("llm"));
    assertFalse(AIPlayerHandler.isAIPlayer("human"));
    assertFalse(AIPlayerHandler.isAIPlayer(null));
  }

  @Test
  void decide_aiType_usesCallHeuristic() {
    GameState gs = mockPokerGameState();
    AIPlayerHandler handler = new AIPlayerHandler();
    AIDecisionResult r = handler.decide(gs, "bot1", List.of("fold", "call", "raise"), "ai");
    assertEquals("call", r.action());
  }

  @Test
  void recordHumanActionAndReset_doNotThrow() {
    AIPlayerHandler handler = new AIPlayerHandler();
    handler.recordHumanAction("You", "check", "flop");
    handler.recordHumanAction("You", "raise", 30, "flop");
    handler.resetHandLog();
  }

  @Test
  void decide_validatesArgs() {
    AIPlayerHandler handler = new AIPlayerHandler();
    GameState gs = mockPokerGameState();
    assertThrows(NullPointerException.class,
        () -> handler.decide(null, "bot1", List.of("call"), "ai"));
    assertThrows(NullPointerException.class,
        () -> handler.decide(gs, null, List.of("call"), "ai"));
    assertThrows(NullPointerException.class,
        () -> handler.decide(gs, "bot1", null, "ai"));
  }

  private static GameState mockPokerGameState() {
    GameState gameState = mock(GameState.class);
    GameDefinition def = new GameDefinition(
        Map.of(),
        Map.of(),
        Map.of(),
        Map.of(),
        null,
        Map.of(),
        List.of(),
        Map.of(),
        Map.of(),
        null,
        null,
        Map.of(),
        new GameMeta("Poker", "", 1, 4, "", ""),
        Map.of());
    when(gameState.definition()).thenReturn(def);

    PlayerState human = new PlayerState("You", "Player", "human", 900);
    PlayerState bot = new PlayerState("bot1", "Player", "ai", 800);
    Map<String, PlayerState> players = new LinkedHashMap<>();
    players.put("You", human);
    players.put("bot1", bot);
    when(gameState.players()).thenReturn(players);
    when(gameState.turnOrder()).thenReturn(List.of("You", "bot1"));
    when(gameState.currentPhase()).thenReturn("preFlop");
    when(gameState.getVariable("tableBet")).thenReturn(0);
    when(gameState.getVariable("dealerButtonIndex")).thenReturn(0);
    when(gameState.getParam("smallBlind")).thenReturn(5);
    when(gameState.getParam("bigBlind")).thenReturn(10);
    when(gameState.hasPool("pot")).thenReturn(false);
    when(gameState.hasZone("hand_bot1")).thenReturn(false);
    when(gameState.hasZone("communityCards")).thenReturn(false);
    return gameState;
  }
}
