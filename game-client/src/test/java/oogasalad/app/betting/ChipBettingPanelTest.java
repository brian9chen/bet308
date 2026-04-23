package oogasalad.app.betting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import oogasalad.view.betting.ChipBettingModel;
import oogasalad.view.betting.ChipBettingPanel;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameParameter;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.engine.AuthoredGameEngine;
import org.junit.jupiter.api.Test;

class ChipBettingPanelTest {

  @Test
  void hasNumberInput_falseWhenEmpty() {
    assertFalse(ChipBettingPanel.hasNumberInput(List.of()));
  }

  @Test
  void hasNumberInput_falseWhenNoNumberType() {
    List<Map<String, Object>> inputs = List.of(
        Map.of("name", "x", "type", "card"),
        Map.of("name", "y", "type", "player"));
    assertFalse(ChipBettingPanel.hasNumberInput(inputs));
  }

  @Test
  void hasNumberInput_trueWhenNumberPresent() {
    List<Map<String, Object>> inputs = List.of(
        Map.of("name", "amount", "type", "number", "min", 1, "max", 100));
    assertTrue(ChipBettingPanel.hasNumberInput(inputs));
  }

  @Test
  void hasNumberInput_trueWhenMixedWithOtherTypes() {
    List<Map<String, Object>> inputs = List.of(
        Map.of("name", "pick", "type", "card"),
        Map.of("name", "bet", "type", "number"));
    assertTrue(ChipBettingPanel.hasNumberInput(inputs));
  }

  // ── resolveNumericMeta: numeric values, $params interpolation, optional max ──────────────

  @Test
  void resolveNumericMeta_nullRaw_returnsFallback() {
    AuthoredGameEngine engine = engineWithParams(Map.of());

    assertEquals(77, ChipBettingPanel.resolveNumericMeta(engine.expressionEvaluator(), null, 77));
  }

  @Test
  void resolveNumericMeta_missingMax_returnsNoMaxSentinel() {
    AuthoredGameEngine engine = engineWithParams(Map.of());
    Map<String, Object> input = Map.of("name", "raiseAmount", "type", "number", "min", 10);

    int resolvedMax = ChipBettingPanel.resolveNumericMeta(
        engine.expressionEvaluator(), input.get("max"), ChipBettingPanel.NO_MAX);

    assertEquals(ChipBettingPanel.NO_MAX, resolvedMax,
        "missing max should fall back to NO_MAX (unbounded)");
  }

  @Test
  void resolveNumericMeta_integerValue_returnsInt() {
    AuthoredGameEngine engine = engineWithParams(Map.of());

    assertEquals(42, ChipBettingPanel.resolveNumericMeta(engine.expressionEvaluator(), 42, 0));
  }

  @Test
  void resolveNumericMeta_numericString_returnsInt() {
    AuthoredGameEngine engine = engineWithParams(Map.of());

    assertEquals(250, ChipBettingPanel.resolveNumericMeta(engine.expressionEvaluator(), "250", 0));
  }

  @Test
  void resolveNumericMeta_paramInterpolation_resolvesFromGameState() {
    AuthoredGameEngine engine = engineWithParams(Map.of(
        "minBet", new GameParameter("number", 25),
        "maxBet", new GameParameter("number", 750)));

    assertEquals(25,
        ChipBettingPanel.resolveNumericMeta(engine.expressionEvaluator(), "$params.minBet", 1));
    assertEquals(750,
        ChipBettingPanel.resolveNumericMeta(engine.expressionEvaluator(), "$params.maxBet", 1));
  }

  @Test
  void resolveNumericMeta_paramInterpolation_bigBlind_resolvesForPoker() {
    AuthoredGameEngine engine = engineWithParams(Map.of(
        "bigBlind", new GameParameter("number", 20)));

    assertEquals(20,
        ChipBettingPanel.resolveNumericMeta(engine.expressionEvaluator(), "$params.bigBlind", 1));
  }

  @Test
  void resolveNumericMeta_unresolvedParam_fallsBack() {
    AuthoredGameEngine engine = engineWithParams(Map.of());

    int resolved =
        ChipBettingPanel.resolveNumericMeta(
            engine.expressionEvaluator(), "$params.nonexistent", 99);

    assertEquals(99, resolved,
        "reference to an undefined param should fall back gracefully");
  }

  private static AuthoredGameEngine engineWithParams(Map<String, GameParameter> params) {
    GameDefinition def = new GameDefinition(
        Map.of(),
        Map.of(),
        new LinkedHashMap<>(Map.of(
            "hand", new ZoneDefinition("hand", null, Map.of(), "stack", true))),
        Map.of(),
        new PlayerDefinition(null, "Player", "human", 1000),
        new LinkedHashMap<>(params),
        List.of(),
        Map.of());
    return new AuthoredGameEngine(def, List.of("Alice"), new Random(0));
  }
}
