package oogasalad.model.uno.action;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import oogasalad.model.rules.GameAction;
import oogasalad.model.table.UnoRulesTableState;
import oogasalad.model.uno.config.ActionDef;
import oogasalad.model.uno.config.MatchExpressionConfig;
import oogasalad.model.uno.config.PropertyPayloadConfig;
import oogasalad.model.uno.config.UNOConfig;
import oogasalad.model.uno.card.UNOCard;
import org.junit.jupiter.api.Test;

class UnoActionRuntimeTest {

  @Test
  void defaultPlayCard_allowsEmptyDiscard() {
    UnoAction a = UnoActionRuntime.defaultPlayCard();
    UNOCard played = new UNOCard("p1", "red", 3, null);
    assertTrue(a.condition().evaluate(new EvaluationContext(played, Optional.empty())));
  }

  @Test
  void defaultPlayCard_allowsAnyOnWildTop() {
    UnoAction a = UnoActionRuntime.defaultPlayCard();
    UNOCard played = new UNOCard("p1", "red", 3, null);
    UNOCard top = new UNOCard("t1", "wild", null, null);
    assertTrue(a.condition().evaluate(new EvaluationContext(played, Optional.of(top))));
  }

  @Test
  void fromConfig_emptyActions_fallsBackToDefault() {
    UNOConfig cfg = UNOConfig.placeholder();
    UnoAction a = UnoActionRuntime.resolvePlayCard(cfg);
    assertTrue(a.condition().evaluate(new EvaluationContext(new UNOCard("p", "wild", 0, null), Optional.empty())));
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
  void fromActionDef_customParityMatch() {
    MatchExpressionConfig match =
        new MatchExpressionConfig(
            1,
            false,
            List.of(new PropertyPayloadConfig("rank", "mod", "==", List.of(2), null)));
    ActionDef def = new ActionDef("PLAY_CARD", match, "CARD_PLAY");
    UnoAction a = UnoActionRuntime.fromActionDef(def);
    UNOCard top = new UNOCard("t1", "red", 4, null);
    UNOCard played = new UNOCard("p1", "blue", 6, null);
    assertTrue(a.condition().evaluate(new EvaluationContext(played, Optional.of(top))));
  }
}
