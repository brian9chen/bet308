package oogasalad.model.uno.action;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
    UNOCard top = new UNOCard("t1", "t1", "red", 3, null, List.of());
    UNOCard played = new UNOCard("p1", "p1", "red", 9, null, List.of());
    assertTrue(MatchCardCondition.classicUno().hasMatch(played, Optional.of(top)));
  }

  @Test
  void classicUno_sameRankMatches() {
    UNOCard top = new UNOCard("t1", "t1", "blue", 3, null, List.of());
    UNOCard played = new UNOCard("p1", "p1", "red", 3, null, List.of());
    assertTrue(MatchCardCondition.classicUno().hasMatch(played, Optional.of(top)));
  }

  @Test
  void classicUno_wildPlayedMatches() {
    UNOCard top = new UNOCard("t1", "t1", "blue", 2, null, List.of());
    UNOCard played = new UNOCard("p1", "p1", "wild", 0, null, List.of());
    assertTrue(MatchCardCondition.classicUno().hasMatch(played, Optional.of(top)));
  }

  @Test
  void classicUno_noMatchWhenDifferent() {
    UNOCard top = new UNOCard("t1", "t1", "blue", 2, null, List.of());
    UNOCard played = new UNOCard("p1", "p1", "red", 3, null, List.of());
    assertFalse(MatchCardCondition.classicUno().hasMatch(played, Optional.of(top)));
  }

  @Test
  void classicUno_differentColorAndRankNumberCards_noMatch() {
    UNOCard top = new UNOCard("t1", "t1", "blue", 9, null, List.of());
    UNOCard played = new UNOCard("p1", "p1", "red", 8, null, List.of());
    assertFalse(MatchCardCondition.classicUno().hasMatch(played, Optional.of(top)));
  }

  @Test
  void parity_sameRemainderMatches_viaConfig() {
    MatchExpressionConfig cfg =
        new MatchExpressionConfig(
            1,
            false,
            List.of(
                new PropertyPayloadConfig("rank", "%", "==", List.of(2), null)));
    MatchCardCondition cond = cfg.toMatchCardCondition();
    UNOCard top = new UNOCard("t1", "t1", "red", 4, null, List.of());
    UNOCard played = new UNOCard("p1", "p1", "blue", 6, null, List.of());
    assertTrue(cond.hasMatch(played, Optional.of(top)));
  }

  @Test
  void emptyTop_noMatch() {
    UNOCard played = new UNOCard("p1", "p1", "red", 1, null, List.of());
    assertFalse(MatchCardCondition.classicUno().hasMatch(played, Optional.empty()));
  }

  @Test
  void remainder_requiresDivisorInFunctionArgs() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new PropertyPayload(
                "rank",
                PropertyFunction.REMAINDER,
                List.of(),
                PropertyEvaluator.EQUALS,
                Optional.empty()));
  }

  @Test
  void identity_rejectsExtraFunctionArgs() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new PropertyPayload(
                "color",
                PropertyFunction.IDENTITY,
                List.of(2),
                PropertyEvaluator.EQUALS,
                Optional.empty()));
  }

  @Test
  void minFunction_twoArgs() {
    assertEquals(
        1.0,
        (double) PropertyFunction.callFunction(PropertyFunction.MIN, null, List.of(3, 1)),
        1e-9);
  }

  @Test
  void unknownFunction_throwsIllegalArgumentException() {
    MatchExpressionConfig cfg =
        new MatchExpressionConfig(
            1,
            false,
            List.of(
                new PropertyPayloadConfig("rank", "bogus-fn", "==", List.of(2), null)));

    assertThrows(IllegalArgumentException.class, cfg::toMatchCardCondition);
  }
}
