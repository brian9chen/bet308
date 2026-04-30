package oogasalad.model.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import oogasalad.model.advice.LLMAdviceEngine.AdvicePromptBuilder;
import oogasalad.model.ai.llm.LLMClient;
import oogasalad.model.ai.llm.LLMClient.LLMException;
import oogasalad.model.ai.llm.PromptBuilder;
import oogasalad.model.ai.profile.AiProfileSupport;
import oogasalad.model.ai.profile.AiProfileSupportRegistry;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameMeta;
import oogasalad.model.authoring.profile.AiProfile;
import oogasalad.model.authoring.profile.EngineProfile;
import oogasalad.model.authoring.profile.TableLayout;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import oogasalad.model.runtime.ZoneState;
import org.junit.jupiter.api.Test;

/**
 * @author Brian Chen
 */
public class AIPlayerHandlerTest {

  @Test
  void isAIPlayer_AiLlmAndHuman_ExpectedFlags() {
    assertTrue(AIPlayerHandler.isAIPlayer("ai"));
    assertTrue(AIPlayerHandler.isAIPlayer("llm"));
    assertFalse(AIPlayerHandler.isAIPlayer("human"));
    assertFalse(AIPlayerHandler.isAIPlayer(null));
  }

  @Test
  void decide_PokerStateWithHeuristicAiType_ReturnsCall() {
    GameState gs = mockPokerGameState();
    AIPlayerHandler handler = new AIPlayerHandler();
    AIDecisionResult r = handler.decide(gs, "bot1", List.of("fold", "call", "raise"), "ai");
    assertEquals("call", r.action());
  }

  @Test
  void recordHumanActionAndReset_InvokedWithoutThrowing() {
    AIPlayerHandler handler = new AIPlayerHandler();
    handler.recordHumanAction("You", "check", "flop");
    handler.recordHumanAction("You", "raise", 30, "flop");
    handler.resetHandLog();
  }

  @Test
  void decide_UnoStateWithHeuristicAi_ReturnsPlayOrDrawWithCardIdWhenPlay() {
    GameState gs = mockUnoGameState();
    AIPlayerHandler handler = new AIPlayerHandler();
    AIDecisionResult r = handler.decide(gs, "AI_1", List.of("playCard", "drawCard"), "ai");
    assertTrue("playCard".equals(r.action()) || "drawCard".equals(r.action()),
        "UNO AI should pick playCard or drawCard");
    if ("playCard".equals(r.action())) {
      assertTrue(r.actionData().containsKey("cardId"), "playCard should include cardId");
    }
  }

  @Test
  void decide_NullStatePlayerOrActionList_ThrowsNullPointer() {
    AIPlayerHandler handler = new AIPlayerHandler();
    GameState gs = mockPokerGameState();
    assertThrows(NullPointerException.class,
        () -> handler.decide(null, "bot1", List.of("call"), "ai"));
    assertThrows(NullPointerException.class,
        () -> handler.decide(gs, null, List.of("call"), "ai"));
    assertThrows(NullPointerException.class,
        () -> handler.decide(gs, "bot1", null, "ai"));
  }

  @Test
  void decide_CustomProfileSupport_UsesRegisteredFallback() {
    AiProfileSupportRegistry registry = new AiProfileSupportRegistry();
    registry.register(customSupport(AiProfile.POKER, "customAction"));
    AIPlayerHandler handler = new AIPlayerHandler(registry);

    AIDecisionResult result =
        handler.decide(mockPokerGameState(), "bot1", List.of("customAction"), "ai");

    assertEquals("customAction", result.action());
  }

  @Test
  void decide_LlmPlayerWithoutClient_UsesRegisteredFallback() {
    AiProfileSupportRegistry registry = new AiProfileSupportRegistry();
    registry.register(customSupport(AiProfile.POKER, "fallbackAction"));
    AIPlayerHandler handler = new AIPlayerHandler(registry);

    AIDecisionResult result =
        handler.decide(mockPokerGameState(), "bot1", List.of("fallbackAction", "llmAction"), "llm");

    assertEquals("fallbackAction", result.action());
  }

  @Test
  void defaultConstructor_decidesPokerAiWithoutThrowing() {
    AIPlayerHandler handler = new AIPlayerHandler();
    AIDecisionResult r =
        handler.decide(mockPokerGameState(), "bot1", List.of("fold", "call"), "ai");
    assertEquals("call", r.action());
  }

  @Test
  void registryOnlyConstructor_usesFallbackWhenNoLlmClient() {
    AiProfileSupportRegistry registry = new AiProfileSupportRegistry();
    registry.register(customSupport(AiProfile.POKER, "check"));
    AIPlayerHandler handler = new AIPlayerHandler(registry);
    AIDecisionResult r =
        handler.decide(mockPokerGameState(), "bot1", List.of("fold", "check"), "ai");
    assertEquals("check", r.action());
  }

  @Test
  void decide_definitionWithNullMeta_routesThroughBuiltinPoker() {
    GameState gs = mockPokerGameStateWithNullMeta();
    AIPlayerHandler handler = new AIPlayerHandler();
    AIDecisionResult r = handler.decide(gs, "bot1", List.of("fold", "call"), "ai");
    assertEquals("call", r.action());
  }

  @Test
  void decide_lowballProfileWithPairedHand_prefersFold() {
    AIPlayerHandler handler = new AIPlayerHandler();

    AIDecisionResult result =
        handler.decide(
            mockLowballGameState(
                List.of("king_hearts", "king_clubs", "seven_diamonds", "four_spades", "two_hearts")),
            "bot1",
            List.of("fold", "call", "raise"),
            "ai");

    assertEquals("fold", result.action());
  }

  @Test
  void decide_lowballProfileWithSmoothEightLow_callsInsteadOfFolding() {
    AIPlayerHandler handler = new AIPlayerHandler();

    AIDecisionResult result =
        handler.decide(
            mockLowballGameState(
                List.of("ace_hearts", "two_clubs", "four_diamonds", "six_spades", "eight_hearts")),
            "bot1",
            List.of("fold", "call"),
            "ai");

    assertEquals("call", result.action());
  }

  @Test
  void decide_llmPlayerOnUnoGame_invokesLlmClient() throws LLMException {
    LLMClient client = mock(LLMClient.class);
    when(client.complete(any(), any())).thenReturn("drawCard");
    AIPlayerHandler handler = new AIPlayerHandler(client);
    AIDecisionResult r =
        handler.decide(mockUnoGameState(), "AI_1", List.of("playCard", "drawCard"), "llm");
    assertEquals("drawCard", r.action());
    verify(client).complete(any(), any());
  }

  @Test
  void decide_LlmPlayerWithInjectedClient_UsesLlmEngine() throws LLMException {
    AiProfileSupportRegistry registry = new AiProfileSupportRegistry();
    registry.register(customSupport(AiProfile.POKER, "fallbackAction"));
    LLMClient client = mock(LLMClient.class);
    when(client.complete("")).thenReturn("llmAction");
    AIPlayerHandler handler = new AIPlayerHandler(registry, client);

    AIDecisionResult result =
        handler.decide(mockPokerGameState(), "bot1", List.of("fallbackAction", "llmAction"), "llm");

    assertEquals("llmAction", result.action());
    verify(client).complete("");
  }

  private static GameState mockUnoGameState() {
    GameState gameState = mock(GameState.class);
    GameDefinition def = new GameDefinition(
        Map.of(
            "5_of_red", new CardTemplate("5_of_red", "Red 5", "Red", "5", "red", List.of(5), List.of(), "", ""),
            "3_of_blue", new CardTemplate("3_of_blue", "Blue 3", "Blue", "3", "blue", List.of(3), List.of(), "", "")
        ),
        Map.of(), Map.of(), Map.of(), null, Map.of(), List.of(), Map.of(),
        Map.of(), null, null, Map.of(),
        new GameMeta("UNO", "Match cards", 2, 8, "shedding", "uno.png",
            EngineProfile.UNO, AiProfile.UNO, TableLayout.ROWS),
        Map.of());
    when(gameState.definition()).thenReturn(def);

    PlayerState human = new PlayerState("You", "Player", "human", 0);
    PlayerState ai = new PlayerState("AI_1", "Player", "ai", 0);
    Map<String, PlayerState> players = new LinkedHashMap<>();
    players.put("You", human);
    players.put("AI_1", ai);
    when(gameState.players()).thenReturn(players);
    when(gameState.turnOrder()).thenReturn(List.of("You", "AI_1"));
    when(gameState.currentPhase()).thenReturn("playRound");
    when(gameState.getVariable("currentColor")).thenReturn("Red");
    when(gameState.getVariable("direction")).thenReturn(1);

    ZoneState aiHand = new ZoneState("hand_AI_1");
    aiHand.addToTop(new CardInstance("card_0", "5_of_red", true));
    aiHand.addToTop(new CardInstance("card_1", "3_of_blue", true));
    when(gameState.hasZone("hand_AI_1")).thenReturn(true);
    when(gameState.zone("hand_AI_1")).thenReturn(aiHand);

    when(gameState.hasZone("hand_You")).thenReturn(true);
    ZoneState humanHand = new ZoneState("hand_You");
    humanHand.addToTop(new CardInstance("card_10", "5_of_red", true));
    when(gameState.zone("hand_You")).thenReturn(humanHand);

    ZoneState discardPile = new ZoneState("discardPile");
    discardPile.addToTop(new CardInstance("card_99", "5_of_red", true));
    when(gameState.hasZone("discardPile")).thenReturn(true);
    when(gameState.zone("discardPile")).thenReturn(discardPile);
    when(gameState.getCardTemplate("5_of_red")).thenReturn(
        new CardTemplate("5_of_red", "Red 5", "Red", "5", "red", List.of(5), List.of(), "", ""));
    when(gameState.getCardTemplate("3_of_blue")).thenReturn(
        new CardTemplate("3_of_blue", "Blue 3", "Blue", "3", "blue", List.of(3), List.of(), "", ""));

    ZoneState drawPile = new ZoneState("drawPile");
    when(gameState.hasZone("drawPile")).thenReturn(true);
    when(gameState.zone("drawPile")).thenReturn(drawPile);

    return gameState;
  }

  private static GameState mockPokerGameStateWithNullMeta() {
    GameState gameState = mock(GameState.class);
    GameDefinition def =
        new GameDefinition(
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
            null,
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
        new GameMeta("Poker", "", 1, 4, "", "",
            EngineProfile.POKER, AiProfile.POKER, TableLayout.POKER_RING),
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

  private static GameState mockLowballGameState(List<String> holeCardIds) {
    GameState gameState = mock(GameState.class);
    GameDefinition def = new GameDefinition(
        Map.of(
            "ace_hearts", new CardTemplate("ace_hearts", "Ace", "Hearts", "Ace", "red", List.of(1), List.of("ace"), "", ""),
            "two_hearts", new CardTemplate("two_hearts", "Two", "Hearts", "2", "red", List.of(2), List.of(), "", ""),
            "two_clubs", new CardTemplate("two_clubs", "Two", "Clubs", "2", "black", List.of(2), List.of(), "", ""),
            "four_diamonds", new CardTemplate("four_diamonds", "Four", "Diamonds", "4", "red", List.of(4), List.of(), "", ""),
            "four_spades", new CardTemplate("four_spades", "Four", "Spades", "4", "black", List.of(4), List.of(), "", ""),
            "six_spades", new CardTemplate("six_spades", "Six", "Spades", "6", "black", List.of(6), List.of(), "", ""),
            "seven_diamonds", new CardTemplate("seven_diamonds", "Seven", "Diamonds", "7", "red", List.of(7), List.of(), "", ""),
            "eight_hearts", new CardTemplate("eight_hearts", "Eight", "Hearts", "8", "red", List.of(8), List.of(), "", ""),
            "king_hearts", new CardTemplate("king_hearts", "King", "Hearts", "King", "red", List.of(13), List.of("face"), "", ""),
            "king_clubs", new CardTemplate("king_clubs", "King", "Clubs", "King", "black", List.of(13), List.of("face"), "", "")
        ),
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
        new GameMeta("Ace-to-Five Lowball", "", 2, 6, "", "",
            EngineProfile.POKER, AiProfile.fromId("ace_to_five_lowball"), TableLayout.POKER_RING),
        Map.of());
    when(gameState.definition()).thenReturn(def);

    PlayerState human = new PlayerState("You", "Player", "human", 900);
    human.setCurrentBet(20);
    PlayerState bot = new PlayerState("bot1", "Player", "ai", 800);
    bot.setCurrentBet(20);
    Map<String, PlayerState> players = new LinkedHashMap<>();
    players.put("You", human);
    players.put("bot1", bot);
    when(gameState.players()).thenReturn(players);
    when(gameState.turnOrder()).thenReturn(List.of("You", "bot1"));
    when(gameState.currentPhase()).thenReturn("betting");
    when(gameState.getVariable("tableBet")).thenReturn(20);
    when(gameState.getVariable("dealerButtonIndex")).thenReturn(0);
    when(gameState.getParam("smallBlind")).thenReturn(5);
    when(gameState.getParam("bigBlind")).thenReturn(10);
    when(gameState.hasPool("pot")).thenReturn(true);
    when(gameState.poolValue("pot")).thenReturn(40);
    when(gameState.hasZone("communityCards")).thenReturn(false);

    ZoneState hand = new ZoneState("hand_bot1");
    for (int i = 0; i < holeCardIds.size(); i++) {
      hand.addToTop(new CardInstance("h" + i, holeCardIds.get(i), true));
    }
    when(gameState.hasZone("hand_bot1")).thenReturn(true);
    when(gameState.zone("hand_bot1")).thenReturn(hand);
    for (String cardId : holeCardIds) {
      when(gameState.getCardTemplate(cardId)).thenReturn(def.cardTypes().get(cardId));
    }
    return gameState;
  }

  public static AiProfileSupport customSupport(AiProfile profile, String fallbackAction) {
    return new AiProfileSupport() {
      @Override
      public AiProfile profile() {
        return profile;
      }

      @Override
      public GameContext createContext(GameState gameState, String playerId) {
        return new StubGameContext(profile.id(), playerId);
      }

      @Override
      public AIDecisionEngine fallbackEngine() {
        return (context, actionLog, legalActions) -> AIDecisionResult.of(fallbackAction);
      }

      @Override
      public PromptBuilder promptBuilder() {
        return (context, actionLog, legalActions) -> "";
      }

      @Override
      public AdvicePromptBuilder advicePromptBuilder() {
        return (context, actionLog, legalActions) -> "";
      }

      @Override
      public oogasalad.model.advice.LLMAdviceService.GameContextFactory adviceContextFactory() {
        return (gameState, playerId) -> new StubGameContext(profile.id(), playerId);
      }
    };
  }

  private record StubGameContext(String gameType, String activePlayerId) implements GameContext {
    @Override
    public String currentPhase() {
      return "phase";
    }

    @Override
    public List<String> allPlayerIds() {
      return List.of(activePlayerId);
    }

    @Override
    public Map<String, Integer> playerBalances() {
      return Map.of(activePlayerId, 0);
    }

    @Override
    public String toPromptFragment() {
      return "";
    }
  }
}
