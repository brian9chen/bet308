package oogasalad.model.uno.action;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import oogasalad.model.rules.GameAction;
import oogasalad.model.table.UnoRulesTableState;
import oogasalad.model.uno.config.ActionDef;
import oogasalad.model.uno.config.MatchExpressionConfig;
import oogasalad.model.uno.config.PropertyPayloadConfig;
import oogasalad.model.uno.config.CardDef;
import oogasalad.model.uno.config.CardType;
import oogasalad.model.uno.config.UNOConfig;
import oogasalad.model.uno.UnoDeckFactory;
import oogasalad.model.uno.card.DrawCardEffect;
import oogasalad.model.uno.card.UNOCard;
import org.junit.jupiter.api.Test;

class UnoActionRuntimeTest {

  @Test
  void defaultPlayCard_allowsEmptyDiscard() {
    UnoAction a = UnoActionRuntime.defaultPlayCard();
    UNOCard played = new UNOCard("p1", "p1", "red", 3, null, List.of());
    assertTrue(a.condition().evaluate(new EvaluationContext(played, Optional.empty())));
  }

  @Test
  void defaultPlayCard_allowsAnyOnWildTop() {
    UnoAction a = UnoActionRuntime.defaultPlayCard();
    UNOCard played = new UNOCard("p1", "p1", "red", 3, null, List.of());
    UNOCard top = new UNOCard("t1", "t1", "wild", null, null, List.of());
    assertTrue(a.condition().evaluate(new EvaluationContext(played, Optional.of(top))));
  }

  @Test
  void fromConfig_emptyActions_fallsBackToDefault() {
    UNOConfig cfg = UNOConfig.placeholder();
    UnoAction a = UnoActionRuntime.resolvePlayCard(cfg);
    assertTrue(
        a.condition()
            .evaluate(
                new EvaluationContext(new UNOCard("p", "p", "wild", 0, null, List.of()), Optional.empty())));
  }

  @Test
  void cardPlayEffect_movesToDiscard() {
    UnoRulesTableState table = new UnoRulesTableState(List.of("P1"), 0);
    oogasalad.model.data.Card c = new oogasalad.model.data.Card("c1", "red", "3", null);
    table.playerHand("P1").addCard(c);
    assertDoesNotThrow(
        () ->
            CardPlayEffect.INSTANCE.execute(
                table, GameAction.playCard("P1", "c1")));
    assertTrue(table.playerHand("P1").isEmpty());
    assertFalse(table.dealerHand().isEmpty());
  }

  @Test
  void cardPlayEffect_skipCard_skipsNextSeat() {
    List<oogasalad.model.data.Card> cards =
        UnoDeckFactory.cardsFromDefinitions(
            List.of(
                new CardDef(new CardType("skip1", "blue", null, "SKIP", List.of()), 1)));
    UnoRulesTableState table = new UnoRulesTableState(List.of("P1", "P2", "P3"), 0);
    table.playerHand("P1").addCard(cards.get(0));
    assertEquals("P1", table.turnManager().getCurrentPlayer());
    CardPlayEffect.INSTANCE.execute(table, GameAction.playCard("P1", cards.get(0).getId()));
    assertEquals("P3", table.turnManager().getCurrentPlayer());
  }

  @Test
  void cardPlayEffect_drawTwo_tagsNextPlayer() {
    List<oogasalad.model.data.Card> cards =
        UnoDeckFactory.cardsFromDefinitions(
            List.of(
                new CardDef(new CardType("d2", "blue", null, "DRAW", List.of(2)), 1)));
    UnoRulesTableState table = new UnoRulesTableState(List.of("P1", "P2", "P3"), 0);
    table.playerHand("P1").addCard(cards.get(0));
    CardPlayEffect.INSTANCE.execute(table, GameAction.playCard("P1", cards.get(0).getId()));
    assertEquals("P2", table.turnManager().getCurrentPlayer());
    assertTrue(table.playersManager().pendingTagFor("P2").isPresent());
    assertInstanceOf(
        DrawCardEffect.class, table.playersManager().pendingTagFor("P2").orElseThrow());
    assertEquals(
        2,
        ((DrawCardEffect) table.playersManager().pendingTagFor("P2").orElseThrow()).count());
  }

  @Test
  void fromActionDef_customParityMatch() {
    MatchExpressionConfig match =
        new MatchExpressionConfig(
            1,
            false,
            List.of(new PropertyPayloadConfig("rank", "mod", "==", List.of(2), null)));
    ActionDef def = new ActionDef("PLAY_CARD", match, "CARD_PLAY");
    UnoAction a = UnoActionRuntime.fromActionDef(def);
    UNOCard top = new UNOCard("t1", "t1", "red", 4, null, List.of());
    UNOCard played = new UNOCard("p1", "p1", "blue", 6, null, List.of());
    assertTrue(a.condition().evaluate(new EvaluationContext(played, Optional.of(top))));
  }
}
