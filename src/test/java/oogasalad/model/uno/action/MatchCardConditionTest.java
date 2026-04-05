package oogasalad.model.uno.action;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import oogasalad.model.uno.card.UNOCard;
import oogasalad.model.uno.config.MatchExpressionConfig;
import oogasalad.model.uno.config.PropertyPayloadConfig;
import org.junit.jupiter.api.Test;

class MatchCardConditionTest {

  @Test
  void classicUno_sameColorMatches() {
    UNOCard top = new UNOCard("t1", "red", 3, null);
    UNOCard played = new UNOCard("p1", "red", 9, null);
    assertTrue(MatchCardCondition.classicUno().hasMatch(played, Optional.of(top)));
  }

  @Test
  void classicUno_sameRankMatches() {
    UNOCard top = new UNOCard("t1", "blue", 3, null);
    UNOCard played = new UNOCard("p1", "red", 3, null);
    assertTrue(MatchCardCondition.classicUno().hasMatch(played, Optional.of(top)));
  }

  @Test
  void classicUno_wildPlayedMatches() {
    UNOCard top = new UNOCard("t1", "blue", 2, null);
    UNOCard played = new UNOCard("p1", "wild", 0, null);
    assertTrue(MatchCardCondition.classicUno().hasMatch(played, Optional.of(top)));
  }

  @Test
  void classicUno_noMatchWhenDifferent() {
    UNOCard top = new UNOCard("t1", "blue", 2, null);
    UNOCard played = new UNOCard("p1", "red", 3, null);
    assertFalse(MatchCardCondition.classicUno().hasMatch(played, Optional.of(top)));
  }

  @Test
  void parity_sameRemainderMatches_viaConfig() {
    MatchExpressionConfig cfg =
        new MatchExpressionConfig(
            1,
            false,
            List.of(
                new PropertyPayloadConfig("rank", "%", "==", 2, null)));
    MatchCardCondition cond = cfg.toMatchCardCondition();
    UNOCard top = new UNOCard("t1", "red", 4, null);
    UNOCard played = new UNOCard("p1", "blue", 6, null);
    assertTrue(cond.hasMatch(played, Optional.of(top)));
  }

  @Test
  void emptyTop_noMatch() {
    UNOCard played = new UNOCard("p1", "red", 1, null);
    assertFalse(MatchCardCondition.classicUno().hasMatch(played, Optional.empty()));
  }
}
