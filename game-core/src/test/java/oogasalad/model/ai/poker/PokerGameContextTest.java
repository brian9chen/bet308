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
}
