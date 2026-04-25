package oogasalad.model.ai.uno;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import oogasalad.model.ai.uno.UnoGameContext.HandCard;
import oogasalad.model.ai.uno.UnoGameContext.PlayableCard;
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
class UnoGameContextTest {

  @Test
  void builder_PopulatedFieldValues_ImmutableUnoStateAndActorLabels() {
    UnoGameContext ctx = new UnoGameContext.Builder()
        .activePlayerId("AI_1")
        .currentPhase("playRound")
        .allPlayerIds(List.of("AI_1", "You"))
        .currentColor("Red")
        .direction(1)
        .drawPileSize(50)
        .topDiscard("Red", "7", "Red 7")
        .hand(List.of(
            new HandCard("card_0", "Red 5", "Red", "5"),
            new HandCard("card_1", "Wild", "Wild", "Wild")))
        .playableCards(List.of(
            new PlayableCard("card_0", "5_of_red", "Red", "5")))
        .opponentHandSizes(Map.of("You", 4))
        .humanPlayerIds(Set.of("You"))
        .build();

    assertEquals("uno", ctx.gameType());
    assertEquals("AI_1", ctx.activePlayerId());
    assertEquals("Red", ctx.currentColor());
    assertEquals(1, ctx.direction());
    assertEquals(50, ctx.drawPileSize());
    assertEquals("Red 7", ctx.topDiscardDisplay());
    assertEquals(2, ctx.hand().size());
    assertEquals(1, ctx.playableCards().size());
    assertEquals("Human player", ctx.actionHistoryActorLabel("You"));
    assertEquals("AI_1", ctx.actionHistoryActorLabel("AI_1"));
  }

  @Test
  void toPromptFragment_ConstructedState_ContainsUnoRulesAndStrings() {
    UnoGameContext ctx = new UnoGameContext.Builder()
        .activePlayerId("AI_1")
        .currentPhase("playRound")
        .allPlayerIds(List.of("AI_1", "You"))
        .currentColor("Blue")
        .direction(-1)
        .drawPileSize(30)
        .topDiscard("Blue", "Skip", "Blue Skip")
        .hand(List.of(new HandCard("c1", "Red 3", "Red", "3")))
        .playableCards(List.of())
        .opponentHandSizes(Map.of("You", 1))
        .humanPlayerIds(Set.of("You"))
        .build();

    String fragment = ctx.toPromptFragment();
    assertTrue(fragment.contains("UNO"));
    assertTrue(fragment.contains("Blue"));
    assertTrue(fragment.contains("counter-clockwise"));
    assertTrue(fragment.contains("Blue Skip"));
    assertTrue(fragment.contains("Red 3"));
    assertTrue(fragment.contains("UNO!"));
  }

  @Test
  void builder_WithoutActivePlayer_ThrowsOnBuild() {
    assertThrows(NullPointerException.class,
        () -> new UnoGameContext.Builder().build());
  }

  @Test
  void fromGameState_MockedUnoState_SnapshotsKeyFields() {
    GameState gs = mockUnoGameState();

    UnoGameContext ctx = UnoGameContext.fromGameState(gs, "AI_1");

    assertEquals("uno", ctx.gameType());
    assertEquals("AI_1", ctx.activePlayerId());
    assertEquals("Red", ctx.currentColor());
    assertEquals(1, ctx.direction());
    assertEquals("playRound", ctx.currentPhase());
    assertEquals(2, ctx.hand().size());
    assertEquals("Red 5", ctx.topDiscardDisplay());
    assertEquals(40, ctx.drawPileSize());
    assertTrue(ctx.opponentHandSizes().containsKey("You"));
    assertEquals(3, ctx.opponentHandSizes().get("You"));
  }

  @Test
  void fromGameState_StandardDiscard_ProducesRedMatchingPlayable() {
    GameState gs = mockUnoGameState();

    UnoGameContext ctx = UnoGameContext.fromGameState(gs, "AI_1");

    assertFalse(ctx.playableCards().isEmpty());
    boolean hasRedCard = ctx.playableCards().stream()
        .anyMatch(c -> "Red".equalsIgnoreCase(c.suit()));
    assertTrue(hasRedCard, "Should have a Red card playable against Red active color");
  }

  @Test
  void fromGameState_NullStateOrViewId_ThrowsNullPointer() {
    assertThrows(NullPointerException.class,
        () -> UnoGameContext.fromGameState(null, "x"));
    assertThrows(NullPointerException.class,
        () -> UnoGameContext.fromGameState(mock(GameState.class), null));
  }

  private static GameState mockUnoGameState() {
    GameState gs = mock(GameState.class);
    GameDefinition def = new GameDefinition(
        Map.of(
            "5_of_red", new CardTemplate("5_of_red", "Red 5", "Red", "5", "red", List.of(5), List.of(), "", ""),
            "3_of_blue", new CardTemplate("3_of_blue", "Blue 3", "Blue", "3", "blue", List.of(3), List.of(), "", ""),
            "5_of_green", new CardTemplate("5_of_green", "Green 5", "Green", "5", "green", List.of(5), List.of(), "", "")
        ),
        Map.of(), Map.of(), Map.of(), null, Map.of(), List.of(), Map.of(),
        Map.of(), null, null, Map.of(),
        new GameMeta("UNO", "Match cards", 2, 8, "shedding", "uno.png"),
        Map.of());
    when(gs.definition()).thenReturn(def);

    PlayerState human = new PlayerState("You", "Player", "human", 0);
    PlayerState ai = new PlayerState("AI_1", "Player", "ai", 0);
    Map<String, PlayerState> players = new LinkedHashMap<>();
    players.put("You", human);
    players.put("AI_1", ai);
    when(gs.players()).thenReturn(players);
    when(gs.turnOrder()).thenReturn(List.of("You", "AI_1"));
    when(gs.currentPhase()).thenReturn("playRound");
    when(gs.getVariable("currentColor")).thenReturn("Red");
    when(gs.getVariable("direction")).thenReturn(1);

    ZoneState aiHand = new ZoneState("hand_AI_1");
    aiHand.addToTop(new CardInstance("card_0", "5_of_red", true));
    aiHand.addToTop(new CardInstance("card_1", "3_of_blue", true));
    when(gs.hasZone("hand_AI_1")).thenReturn(true);
    when(gs.zone("hand_AI_1")).thenReturn(aiHand);

    ZoneState humanHand = new ZoneState("hand_You");
    humanHand.addToTop(new CardInstance("card_10", "5_of_green", true));
    humanHand.addToTop(new CardInstance("card_11", "5_of_green", true));
    humanHand.addToTop(new CardInstance("card_12", "5_of_green", true));
    when(gs.hasZone("hand_You")).thenReturn(true);
    when(gs.zone("hand_You")).thenReturn(humanHand);

    ZoneState discardPile = new ZoneState("discardPile");
    discardPile.addToTop(new CardInstance("card_99", "5_of_red", true));
    when(gs.hasZone("discardPile")).thenReturn(true);
    when(gs.zone("discardPile")).thenReturn(discardPile);
    when(gs.getCardTemplate("5_of_red")).thenReturn(
        new CardTemplate("5_of_red", "Red 5", "Red", "5", "red", List.of(5), List.of(), "", ""));
    when(gs.getCardTemplate("3_of_blue")).thenReturn(
        new CardTemplate("3_of_blue", "Blue 3", "Blue", "3", "blue", List.of(3), List.of(), "", ""));
    when(gs.getCardTemplate("5_of_green")).thenReturn(
        new CardTemplate("5_of_green", "Green 5", "Green", "5", "green", List.of(5), List.of(), "", ""));

    ZoneState drawPile = new ZoneState("drawPile");
    for (int i = 0; i < 40; i++) {
      drawPile.addToTop(new CardInstance("dp_" + i, "5_of_red", false));
    }
    when(gs.hasZone("drawPile")).thenReturn(true);
    when(gs.zone("drawPile")).thenReturn(drawPile);

    return gs;
  }
}
