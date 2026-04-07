package oogasalad.model.uno;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import oogasalad.model.data.Card;
import oogasalad.model.uno.UnoDeckFactory;
import oogasalad.model.uno.end.AnyPlayerHandEmptyCondition;
import oogasalad.model.uno.end.EmptyHandWinsPolicy;
import oogasalad.model.uno.end.UnoTableReadView;
import oogasalad.model.rules.ActionType;
import oogasalad.model.rules.GameAction;
import oogasalad.model.rules.GamePhase;
import oogasalad.model.rules.RoundResult;
import oogasalad.model.table.UnoRulesTableState;
import oogasalad.model.uno.action.EvaluationContext;
import oogasalad.model.uno.action.UnoAction;
import oogasalad.model.uno.action.UnoActionRuntime;
import oogasalad.model.uno.card.DrawCardEffect;
import oogasalad.model.uno.card.SkipTurnEffect;
import oogasalad.model.uno.config.CardDef;
import oogasalad.model.uno.config.CardType;
import oogasalad.model.uno.config.UNOConfig;
import oogasalad.model.uno.player.DefaultPlayersManager;
import org.junit.jupiter.api.Test;

class UnoRulesTest {

  @Test
  void setupTable_dealsSevenAndStarterDiscard() {
    Random random = new Random(12345L);
    UnoRules rules = new UnoRules("uno", UNOConfig.placeholder(), random);
    UnoRulesTableState table = new UnoRulesTableState(List.of("P1", "P2"), 0);
    rules.setupTable(table, random);
    assertEquals(GamePhase.PLAYING, table.phase());
    assertEquals(7, table.playerHand("P1").size());
    assertEquals(7, table.playerHand("P2").size());
    assertEquals(1, table.dealerHand().size());
    assertFalse(table.shoe().isEmpty());
  }

  @Test
  void wildPlay_requiresChosenColor() {
    Random random = new Random(2L);
    UnoRules rules = new UnoRules("uno", UNOConfig.placeholder(), random);
    UnoRulesTableState table = new UnoRulesTableState(List.of("P1", "P2"), 0);
    rules.setupTable(table, random);
    String active = table.activePlayerId();
    Card wild =
        UnoDeckFactory.cardsFromDefinitions(
                List.of(new CardDef(new CardType("wild_plain", "wild", null, null, List.of()), 1)))
            .get(0);
    table.playerHand(active).addCard(wild);
    assertFalse(
        rules.validateAction(GameAction.playCard(active, wild.getId()), table).valid());
  }

  @Test
  void drawTag_blocksPlayUntilDraw() {
    Random random = new Random(1L);
    UnoRules rules = new UnoRules("uno", UNOConfig.placeholder(), random);
    UnoRulesTableState table = new UnoRulesTableState(List.of("P1", "P2"), 0);
    rules.setupTable(table, random);
    String active = table.activePlayerId();
    assertTrue(
        table.playersManager() instanceof DefaultPlayersManager,
        "test expects DefaultPlayersManager");
    table.playersManager().setTag(active, new DrawCardEffect(2));
    Card anyInHand = table.playerHand(active).getCard(0);
    var play = GameAction.playCard(active, anyInHand.getId());
    assertFalse(rules.validateAction(play, table).valid());
    var draw = GameAction.of(ActionType.DRAW_CARD, active);
    assertTrue(rules.validateAction(draw, table).valid());
    int handBefore = table.playerHand(active).size();
    rules.applyAction(draw, table);
    assertTrue(table.playersManager().pendingTagFor(active).isEmpty());
    assertEquals(handBefore + 2, table.playerHand(active).size());
  }

  @Test
  void playLegalCard_advancesTurn() {
    Random random = new Random(99L);
    UnoRules rules = new UnoRules("uno", UNOConfig.placeholder(), random);
    UnoRulesTableState table = new UnoRulesTableState(List.of("P1", "P2"), 0);
    rules.setupTable(table, random);
    String first = table.activePlayerId();
    String second =
        table.turnManager().getSeatOrder().stream()
            .filter(id -> !id.equals(first))
            .findFirst()
            .orElseThrow();
    Card top = table.dealerHand().getCard(0);
    UnoAction playCardAction = UnoActionRuntime.resolvePlayCard(UNOConfig.placeholder());
    Card toPlay = null;
    for (Card c : table.playerHand(first)) {
      var uno = UnoCardMapper.toUno(c);
      // Skip cards add an extra advance in CardPlayEffect; with two players that wraps back to
      // the same seat, so "next player" is not simply the other seat.
      if (uno.effect().filter(SkipTurnEffect.class::isInstance).isPresent()) {
        continue;
      }
      EvaluationContext ctx = new EvaluationContext(uno, Optional.of(UnoCardMapper.toUno(top)));
      boolean legal = playCardAction.condition().evaluate(ctx);
      if (legal) {
        toPlay = c;
        break;
      }
    }
    assertNotNull(toPlay, "deck should allow at least one legal play from seed");
    Optional<String> wildColor = Optional.empty();
    if (toPlay.hasAttribute(UnoCardMapper.ATTR_UNO_TYPE_ID)) {
      String tid = String.valueOf(toPlay.getAttribute(UnoCardMapper.ATTR_UNO_TYPE_ID));
      String t = tid.toLowerCase(Locale.ROOT);
      if (t.startsWith("wild_") || t.equals("wild")) {
        wildColor = Optional.of("red");
      }
    }
    GameAction playWildOrNormal = GameAction.playCard(first, toPlay.getId(), wildColor);
    assertTrue(rules.validateAction(playWildOrNormal, table).valid());
    rules.applyAction(playWildOrNormal, table);
    assertEquals(second, table.activePlayerId());
  }

  @Test
  void emptyHand_triggersWinOnNextAction() {
    Random random = new Random(42L);
    UnoRules rules = new UnoRules("uno", UNOConfig.placeholder(), random);
    UnoRulesTableState table = new UnoRulesTableState(List.of("P1", "P2"), 0);
    rules.setupTable(table, random);
    String active = table.activePlayerId();
    table.playerHand(active).clear();
    assertTrue(rules.validateAction(GameAction.of(ActionType.CALL_UNO, active), table).valid());
    rules.applyAction(GameAction.of(ActionType.CALL_UNO, active), table);
    assertEquals(GamePhase.RESOLUTION, table.phase());
    Map<String, RoundResult> results = table.roundResults();
    RoundResult activeResult = results.get(active);
    assertNotNull(activeResult);
    assertEquals(RoundResult.UNO_WIN, activeResult.outcomeKey());
  }

  @Test
  void newRound_afterResolution_redealsAndReturnsToPlaying() {
    Random random = new Random(42L);
    UnoRules rules = new UnoRules("uno", UNOConfig.placeholder(), random);
    UnoRulesTableState table = new UnoRulesTableState(List.of("P1", "P2"), 0);
    rules.setupTable(table, random);
    String active = table.activePlayerId();
    table.playerHand(active).clear();
    rules.applyAction(GameAction.of(ActionType.CALL_UNO, active), table);
    assertEquals(GamePhase.RESOLUTION, table.phase());

    var newRound = GameAction.of(ActionType.NEW_ROUND, active);
    assertTrue(rules.validateAction(newRound, table).valid());
    rules.applyAction(newRound, table);

    assertEquals(GamePhase.PLAYING, table.phase());
    assertTrue(table.roundResults().isEmpty());
    assertEquals(7, table.playerHand("P1").size());
    assertEquals(7, table.playerHand("P2").size());
    assertEquals(1, table.dealerHand().size());
  }

  @Test
  void newRound_invalidWhilePlaying() {
    Random random = new Random(1L);
    UnoRules rules = new UnoRules("uno", UNOConfig.placeholder(), random);
    UnoRulesTableState table = new UnoRulesTableState(List.of("P1", "P2"), 0);
    rules.setupTable(table, random);
    String active = table.activePlayerId();
    assertFalse(
        rules.validateAction(GameAction.of(ActionType.NEW_ROUND, active), table).valid());
  }

  @Test
  void endPolicies_seeEmptyHand() {
    UnoRulesTableState table = new UnoRulesTableState(List.of("A", "B"), 0);
    table.playerHand("A").clear();
    var view = new UnoTableReadView(table);
    assertTrue(new AnyPlayerHandEmptyCondition().isGameOver(view));
    assertEquals(Optional.of("A"), new EmptyHandWinsPolicy().winner(view));
  }
}
