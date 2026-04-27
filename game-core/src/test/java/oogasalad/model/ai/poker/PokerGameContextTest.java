package oogasalad.model.ai.poker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameMeta;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import oogasalad.model.runtime.ZoneState;
import org.junit.jupiter.api.Test;

/**
 * @author Brian Chen
 */
class PokerGameContextTest {

  @Test
  void builder_PopulatedFieldValues_ImmutableContextWithPokerTypeAndFragment() {
    PokerGameContext ctx = new PokerGameContext.Builder()
        .activePlayerId("hero")
        .currentPhase("river")
        .allPlayerIds(List.of("hero", "vil"))
        .balance("hero", 400)
        .balance("vil", 600)
        .currentBet("hero", 0)
        .currentBet("vil", 50)
        .foldedPlayers(Set.of())
        .holeCards(List.of("A of Spades"))
        .communityCards(List.of("2 of Hearts"))
        .pot(150)
        .currentBetToMatch(50)
        .smallBlind(5)
        .bigBlind(10)
        .dealerButtonIndex(0)
        .humanPlayerIds(Set.of("vil"))
        .build();

    assertEquals("poker", ctx.gameType());
    assertEquals("hero", ctx.activePlayerId());
    assertEquals(150, ctx.pot());
    assertEquals("Human player", ctx.actionHistoryActorLabel("vil"));
    assertEquals("hero", ctx.actionHistoryActorLabel("hero"));
    assertTrue(ctx.toPromptFragment().contains("A of Spades"));
    assertTrue(ctx.toPromptFragment().contains("Community cards"));
  }

  @Test
  void builder_MissingActiveIdOrPlayerSet_ThrowsNullPointer() {
    assertThrows(NullPointerException.class, () -> new PokerGameContext.Builder()
        .currentPhase("x")
        .build());
    assertThrows(NullPointerException.class, () -> new PokerGameContext.Builder()
        .activePlayerId("a")
        .build());
  }

  @Test
  void fromGameState_PokerViewForPlayer_MapsBetsPotHoleAndLabels() {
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
    human.setCurrentBet(20);
    PlayerState bot = new PlayerState("bot1", "Player", "ai", 800);
    bot.setCurrentBet(20);
    Map<String, PlayerState> players = new LinkedHashMap<>();
    players.put("You", human);
    players.put("bot1", bot);
    when(gameState.players()).thenReturn(players);
    when(gameState.turnOrder()).thenReturn(List.of("You", "bot1"));
    when(gameState.currentPhase()).thenReturn("preFlop");
    when(gameState.getVariable("tableBet")).thenReturn(40);
    when(gameState.getVariable("dealerButtonIndex")).thenReturn(0);
    when(gameState.getParam("smallBlind")).thenReturn(5);
    when(gameState.getParam("bigBlind")).thenReturn(10);
    when(gameState.hasPool("pot")).thenReturn(true);
    when(gameState.poolValue("pot")).thenReturn(100);

    ZoneState hand = new ZoneState("hand_bot1");
    hand.addToTop(new CardInstance("c1", "hearts_king", true));
    when(gameState.hasZone("hand_bot1")).thenReturn(true);
    when(gameState.zone("hand_bot1")).thenReturn(hand);
    when(gameState.hasZone("communityCards")).thenReturn(false);

    CardTemplate king = new CardTemplate(
        "hearts_king", "King", "Hearts", "K", "red", List.of(10), List.of(), "", "");
    when(gameState.getCardTemplate("hearts_king")).thenReturn(king);

    PokerGameContext ctx = PokerGameContext.fromGameState(gameState, "bot1");
    assertEquals(List.of("K of Hearts"), ctx.holeCards());
    assertEquals(140, ctx.pot());
    assertEquals("Human player", ctx.actionHistoryActorLabel("You"));
    assertEquals(40, ctx.currentBetToMatch());
  }

  @Test
  void fromGameState_NullStateOrViewId_ThrowsNullPointer() {
    assertThrows(NullPointerException.class, () -> PokerGameContext.fromGameState(mock(GameState.class), null));
    assertThrows(NullPointerException.class, () -> PokerGameContext.fromGameState(null, "x"));
  }

  @Test
  void actionHistoryActorLabel_nullOrYou_returnsExpectedLabels() {
    PokerGameContext ctx = new PokerGameContext.Builder()
        .activePlayerId("hero")
        .currentPhase("x")
        .allPlayerIds(List.of("hero"))
        .build();
    assertEquals("Unknown", ctx.actionHistoryActorLabel(null));
    assertEquals("Human player", ctx.actionHistoryActorLabel(" You "));
  }

  @Test
  void actionHistoryActorLabel_automatedSeat_notRenamedToHuman() {
    PokerGameContext ctx = new PokerGameContext.Builder()
        .activePlayerId("bot1")
        .currentPhase("flop")
        .allPlayerIds(List.of("ally", "bot1"))
        .humanPlayerIds(Set.of())
        .build();
    assertEquals("ally", ctx.actionHistoryActorLabel("ally"));
  }

  @Test
  void builder_AllGettersAndPromptFragment_ReflectFoldedDealerAndBets() {
    PokerGameContext ctx = new PokerGameContext.Builder()
        .activePlayerId("a")
        .currentPhase("turn")
        .allPlayerIds(List.of("a", "b"))
        .balance("a", 100)
        .balance("b", 200)
        .currentBet("a", 0)
        .currentBet("b", 20)
        .foldedPlayers(Set.of("b"))
        .holeCards(List.of("9 of Clubs"))
        .communityCards(List.of("J of Spades", "2 of Diamonds"))
        .pot(50)
        .currentBetToMatch(20)
        .smallBlind(2)
        .bigBlind(4)
        .dealerButtonIndex(1)
        .humanPlayerIds(Set.of("a"))
        .build();

    assertEquals("turn", ctx.currentPhase());
    assertEquals(50, ctx.pot());
    assertEquals(20, ctx.currentBetToMatch());
    assertEquals(2, ctx.smallBlind());
    assertEquals(4, ctx.bigBlind());
    assertEquals(1, ctx.dealerButtonIndex());
    assertEquals(List.of("9 of Clubs"), ctx.holeCards());
    assertEquals(List.of("J of Spades", "2 of Diamonds"), ctx.communityCards());
    assertEquals(0, (int) ctx.currentBets().get("a"));
    assertEquals(20, (int) ctx.currentBets().get("b"));
    assertTrue(ctx.foldedPlayers().contains("b"));
    assertEquals(200, (int) ctx.playerBalances().get("b"));

    String frag = ctx.toPromptFragment();
    assertTrue(frag.contains("Blinds: 2/4"));
    assertTrue(frag.contains("J of Spades"));
    assertTrue(frag.contains("Community cards:"));
    assertTrue(frag.contains("Seat 0: Human player | Stack: 100 | Bet: 0"));
    assertTrue(frag.contains("Seat 1: b | Stack: 200 | Bet: 20 | FOLDED | DEALER"));
  }

  @Test
  void builder_humanPlayerIdsNull_TreatedAsEmpty() {
    PokerGameContext ctx = new PokerGameContext.Builder()
        .activePlayerId("a")
        .currentPhase("flop")
        .humanPlayerIds(null)
        .allPlayerIds(List.of("x"))
        .build();
    assertEquals("x", ctx.actionHistoryActorLabel("x"));
  }

  @Test
  void fromGameState_inactivePlayersTreatedAsFolded() {
    GameState gameState = mock(GameState.class);
    stubEmptyDefinition(gameState);

    PlayerState active = new PlayerState("a", "Player", "ai", 500);
    active.setCurrentBet(0);
    PlayerState folder = new PlayerState("b", "Player", "human", 500);
    folder.setCurrentBet(0);
    folder.setActive(false);

    Map<String, PlayerState> players = new LinkedHashMap<>();
    players.put("a", active);
    players.put("b", folder);
    when(gameState.players()).thenReturn(players);
    when(gameState.turnOrder()).thenReturn(List.of("a", "b"));
    when(gameState.currentPhase()).thenReturn("flop");
    when(gameState.getVariable("tableBet")).thenReturn(0);
    when(gameState.getVariable("dealerButtonIndex")).thenReturn(0);
    when(gameState.getParam("smallBlind")).thenReturn(5);
    when(gameState.getParam("bigBlind")).thenReturn(10);
    when(gameState.hasPool("pot")).thenReturn(false);
    when(gameState.hasZone("hand_a")).thenReturn(false);
    when(gameState.hasZone("communityCards")).thenReturn(false);

    PokerGameContext ctx = PokerGameContext.fromGameState(gameState, "a");
    assertTrue(ctx.foldedPlayers().contains("b"));
  }

  @Test
  void fromGameState_stringTableBetAndNumericDealer_Resolved() {
    GameState gameState = mock(GameState.class);
    stubEmptyDefinition(gameState);

    PlayerState p = new PlayerState("a", "Player", "ai", 1000);
    p.setCurrentBet(0);
    Map<String, PlayerState> players = Map.of("a", p);
    when(gameState.players()).thenReturn(players);
    when(gameState.turnOrder()).thenReturn(List.of("a"));
    when(gameState.currentPhase()).thenReturn("preFlop");
    when(gameState.getVariable("tableBet")).thenReturn("15");
    when(gameState.getVariable("dealerButtonIndex")).thenReturn(2);
    when(gameState.getParam("smallBlind")).thenReturn(1);
    when(gameState.getParam("bigBlind")).thenReturn(2);
    when(gameState.hasPool("pot")).thenReturn(false);
    when(gameState.hasZone("hand_a")).thenReturn(false);
    when(gameState.hasZone("communityCards")).thenReturn(false);

    PokerGameContext ctx = PokerGameContext.fromGameState(gameState, "a");
    assertEquals(15, ctx.currentBetToMatch());
    assertEquals(2, ctx.dealerButtonIndex());
  }

  @Test
  void fromGameState_invalidDealerString_usesDefaultIndex() {
    GameState gameState = mock(GameState.class);
    stubEmptyDefinition(gameState);

    PlayerState p = new PlayerState("a", "Player", "ai", 1000);
    p.setCurrentBet(0);
    when(gameState.players()).thenReturn(Map.of("a", p));
    when(gameState.turnOrder()).thenReturn(List.of("a"));
    when(gameState.currentPhase()).thenReturn("x");
    when(gameState.getVariable("tableBet")).thenReturn(0);
    when(gameState.getVariable("dealerButtonIndex")).thenReturn("nope");
    when(gameState.getParam("smallBlind")).thenReturn(5);
    when(gameState.getParam("bigBlind")).thenReturn(10);
    when(gameState.hasPool("pot")).thenReturn(false);
    when(gameState.hasZone("hand_a")).thenReturn(false);
    when(gameState.hasZone("communityCards")).thenReturn(false);

    assertEquals(0, PokerGameContext.fromGameState(gameState, "a").dealerButtonIndex());
  }

  @Test
  void fromGameState_communityCardsResolvesAndMissingTemplateFallsBackToId() {
    GameState gameState = mock(GameState.class);
    stubEmptyDefinition(gameState);

    PlayerState p = new PlayerState("a", "Player", "llm", 100);
    p.setCurrentBet(0);
    when(gameState.players()).thenReturn(Map.of("a", p));
    when(gameState.turnOrder()).thenReturn(List.of("a"));
    when(gameState.currentPhase()).thenReturn("flop");
    when(gameState.getVariable("tableBet")).thenReturn(0);
    when(gameState.getVariable("dealerButtonIndex")).thenReturn(0);
    when(gameState.getParam("smallBlind")).thenReturn(5);
    when(gameState.getParam("bigBlind")).thenReturn(10);
    when(gameState.hasPool("pot")).thenReturn(true);
    when(gameState.poolValue("pot")).thenReturn(0);
    when(gameState.hasZone("hand_a")).thenReturn(true);

    ZoneState hand = new ZoneState("hand_a");
    hand.addToTop(new CardInstance("blank", "unknown_type_id", true));
    when(gameState.zone("hand_a")).thenReturn(hand);
    when(gameState.getCardTemplate("unknown_type_id")).thenReturn(null);

    ZoneState board = new ZoneState("communityCards");
    board.addToTop(new CardInstance("b1", "c_ace", true));
    when(gameState.hasZone("communityCards")).thenReturn(true);
    when(gameState.zone("communityCards")).thenReturn(board);

    CardTemplate ace = new CardTemplate("c_ace", "Ace", "Clubs", "A", "black", List.of(1), List.of(), "", "");
    when(gameState.getCardTemplate("c_ace")).thenReturn(ace);

    PokerGameContext ctx = PokerGameContext.fromGameState(gameState, "a");
    assertEquals(List.of("unknown_type_id"), ctx.holeCards());
    assertEquals(List.of("A of Clubs"), ctx.communityCards());
    assertEquals("a", ctx.actionHistoryActorLabel("a"));
  }

  @Test
  void fromGameState_tableBetAsNumberAndBlindsAsStrings_resolved() {
    GameState gameState = mock(GameState.class);
    stubEmptyDefinition(gameState);
    PlayerState p = new PlayerState("a", "P", "ai", 100);
    p.setCurrentBet(0);
    when(gameState.players()).thenReturn(Map.of("a", p));
    when(gameState.turnOrder()).thenReturn(List.of("a"));
    when(gameState.currentPhase()).thenReturn("preFlop");
    when(gameState.getVariable("tableBet")).thenReturn(22.0);
    when(gameState.getVariable("dealerButtonIndex")).thenReturn(0);
    when(gameState.getParam("smallBlind")).thenReturn("6");
    when(gameState.getParam("bigBlind")).thenReturn("12");
    when(gameState.hasPool("pot")).thenReturn(false);
    when(gameState.hasZone("hand_a")).thenReturn(false);
    when(gameState.hasZone("communityCards")).thenReturn(false);

    PokerGameContext ctx = PokerGameContext.fromGameState(gameState, "a");
    assertEquals(22, ctx.currentBetToMatch());
    assertEquals(6, ctx.smallBlind());
    assertEquals(12, ctx.bigBlind());
  }

  @Test
  void fromGameState_LlmSeat_notMarkedHuman() {
    GameState gameState = mock(GameState.class);
    stubEmptyDefinition(gameState);
    PlayerState p = new PlayerState("L", "P", "llm", 50);
    p.setCurrentBet(0);
    when(gameState.players()).thenReturn(Map.of("L", p));
    when(gameState.turnOrder()).thenReturn(List.of("L"));
    when(gameState.currentPhase()).thenReturn("preFlop");
    when(gameState.getVariable("tableBet")).thenReturn(0);
    when(gameState.getVariable("dealerButtonIndex")).thenReturn(0);
    when(gameState.getParam("smallBlind")).thenReturn(5);
    when(gameState.getParam("bigBlind")).thenReturn(10);
    when(gameState.hasPool("pot")).thenReturn(false);
    when(gameState.hasZone("hand_L")).thenReturn(false);
    when(gameState.hasZone("communityCards")).thenReturn(false);

    PokerGameContext ctx = PokerGameContext.fromGameState(gameState, "L");
    assertEquals("L", ctx.actionHistoryActorLabel("L"));
  }

  private void stubEmptyDefinition(GameState gameState) {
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
  }
}
