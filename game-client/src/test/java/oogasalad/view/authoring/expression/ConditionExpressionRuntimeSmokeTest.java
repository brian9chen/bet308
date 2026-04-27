package oogasalad.view.authoring.expression;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameParameter;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.runtime.GameState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Smoke tests: strings produced by {@link ConditionExpressionMapper} (same shape as
 * {@link ConditionBuilderPanel} output) must evaluate without error in {@link ExpressionEvaluator}.
 *
 * @author Carrie Hang
 */
class ConditionExpressionRuntimeSmokeTest {

  private GameState state;
  private ExpressionEvaluator evaluator;
  private ConditionExpressionMapper mapper;

  @BeforeEach
  void setUp() {
    GameDefinition def = new GameDefinition(
        Map.of(),
        Map.of(),
        new LinkedHashMap<>(Map.of(
            "hand", new ZoneDefinition("hand", null, Map.of(), "stack", true),
            "drawPile", new ZoneDefinition("drawPile", null, Map.of(), "stack", false))),
        Map.of("Dealer", new PlayerDefinition("Dealer", "Dealer", "ai", 0)),
        new PlayerDefinition(null, "Player", "human", 1000),
        new LinkedHashMap<>(Map.of("bustThreshold", new GameParameter("number", 21))),
        List.of(),
        Map.of());
    state = new GameState(def, List.of("Alice"), new Random(1));
    evaluator = new ExpressionEvaluator(state);
    mapper = new ConditionExpressionMapper(ConditionSubjectCatalog.loadDefault());

    state.setVariable("player", Map.of(
        "id", "Alice",
        "role", "Player",
        "type", "human",
        "balance", 500,
        "currentBet", 0,
        "score", 0,
        "active", true));
    state.setVariable("playerDone", false);
  }

  @Test
  void evaluateEmitterOutput_HandTotalBelowBustParam_returnsTrue() {
    String expr = mapper.emit(List.of(
        new ConditionExpressionMapper.ConditionRowModel(
            null, "hand_total_current", Map.of(), null, "<", "$params.bustThreshold")));
    assertTrue(evaluator.evaluateBoolean(expr), "empty hand total should be below bust");
  }

  @Test
  void evaluateEmitterOutput_CardCountEqualsZero_returnsTrue() {
    String expr = mapper.emit(List.of(
        new ConditionExpressionMapper.ConditionRowModel(
            null, "card_count_zone", Map.of("zone", "drawPile"), null, "==", "0")));
    assertTrue(evaluator.evaluateBoolean(expr));
  }

  @Test
  void evaluateEmitterOutput_BalancePositive_returnsTrue() {
    String expr = mapper.emit(List.of(
        new ConditionExpressionMapper.ConditionRowModel(
            null, "player_balance", Map.of(), null, ">", "0")));
    assertTrue(evaluator.evaluateBoolean(expr));
  }

  @Test
  void evaluateEmitterOutput_AndConjunction_bothClausesTrue() {
    String expr = mapper.emit(List.of(
        new ConditionExpressionMapper.ConditionRowModel(
            null, "hand_total_current", Map.of(), null, "<", "$params.bustThreshold"),
        new ConditionExpressionMapper.ConditionRowModel(
            "AND (&&)", "card_count_zone", Map.of("zone", "drawPile"), null, "==", "0")));
    assertTrue(evaluator.evaluateBoolean(expr));
  }

  @Test
  void evaluateEmitterOutput_OrConjunction_oneClauseHolds() {
    String expr = mapper.emit(List.of(
        new ConditionExpressionMapper.ConditionRowModel(
            null, "player_count", Map.of(), null, ">", "5"),
        new ConditionExpressionMapper.ConditionRowModel(
            "OR (||)", "active_players", Map.of(), null, ">=", "1")));
    assertTrue(evaluator.evaluateBoolean(expr), "second clause should hold with one human player");
  }

  @Test
  void evaluateEmitterOutput_PlayerActiveTrue_returnsTrue() {
    String expr = mapper.emit(List.of(
        new ConditionExpressionMapper.ConditionRowModel(
            null, "player_active", Map.of(), null, "==", "true")));
    assertTrue(evaluator.evaluateBoolean(expr));
  }

  @Test
  void evaluateRawString_BlackjackHandTotalAndPlayerDone_evaluatesToTrue() {
    String raw =
        "handTotal('hand_$player.id') < $params.bustThreshold && playerDone == false";
    assertDoesNotThrow(() -> evaluator.evaluateBoolean(raw));
    assertTrue(evaluator.evaluateBoolean(raw));
  }

  @Test
  void evaluateRawString_PlayerTypeEqualsHuman_returnsTrue() {
    state.setVariable("player", Map.of(
        "id", "Alice",
        "role", "Player",
        "type", "human",
        "balance", 100,
        "currentBet", 0,
        "score", 0,
        "active", true));
    String raw = "player.type == 'human'";
    assertTrue(evaluator.evaluateBoolean(raw));
  }
}
