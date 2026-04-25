package oogasalad.model.interpreter;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.GameParameter;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.Step;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import org.junit.jupiter.api.Test;

/**
 * Verifies that {@link ActionExecutor#execute(Step.Action)} clamps the {@code bet} amount to the
 * authoring-defined {@code minBet} / {@code maxBet} game parameters.
 *
 * <p>Primary fix: UI & AI bet amounts are wired to {@code $params.minBet} / {@code $params.maxBet}
 * in game JSON. This engine-level clamp is the safety net: it protects against stale data,
 * LLM-produced amounts, and programmatic callers that would otherwise bypass the UI bounds.
 */
class ActionExecutorBetTest {

  private static final int STARTING_BALANCE = 1_000;

  private ActionExecutor executor;
  private GameState state;

  private void setup(Map<String, GameParameter> params) {
    GameDefinition def = new GameDefinition(
        Map.of(),
        Map.of(),
        new LinkedHashMap<>(Map.of(
            "hand", new ZoneDefinition("hand", null, Map.of(), "stack", true))),
        Map.of(),
        new PlayerDefinition(null, "Player", "human", STARTING_BALANCE),
        new LinkedHashMap<>(params),
        List.of(),
        Map.of());
    state = new GameState(def, List.of("Alice"), new Random(0));
    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);
    executor = new ActionExecutor(state, evaluator);
  }

  private void bet(int amount) {
    executor.execute(new Step.Action("bet",
        Map.of("player", "Alice", "amount", amount)));
  }

  private Map<String, GameParameter> limits(Integer min, Integer max) {
    Map<String, GameParameter> params = new LinkedHashMap<>();
    if (min != null) {
      params.put("minBet", new GameParameter("number", min));
    }
    if (max != null) {
      params.put("maxBet", new GameParameter("number", max));
    }
    return params;
  }

  @Test
  void execute_BetActionBelowMinBet_ClampedUpToMin() {
    setup(limits(10, 500));

    bet(5);

    PlayerState ps = state.player("Alice");
    assertEquals(10, ps.currentBet(), "bet below minBet should be clamped up");
    assertEquals(STARTING_BALANCE - 10, ps.balance(), "clamped amount should be debited");
  }

  @Test
  void execute_BetActionAboveMaxBet_ClampedDownToMax() {
    setup(limits(10, 500));

    bet(10_000);

    PlayerState ps = state.player("Alice");
    assertEquals(500, ps.currentBet(), "bet above maxBet should be clamped down");
    assertEquals(STARTING_BALANCE - 500, ps.balance());
  }

  @Test
  void execute_BetInRange_UsesAmountUnchanged() {
    setup(limits(10, 500));

    bet(250);

    PlayerState ps = state.player("Alice");
    assertEquals(250, ps.currentBet());
    assertEquals(STARTING_BALANCE - 250, ps.balance());
  }

  @Test
  void execute_BetWithNoParamLimits_NoClamping() {
    setup(Map.of());

    bet(10_000);

    PlayerState ps = state.player("Alice");
    assertEquals(10_000, ps.currentBet(),
        "without minBet/maxBet params, no clamp should apply");
  }

  @Test
  void execute_OnlyMinBetParam_ClampLowNotHigh() {
    setup(limits(25, null));

    bet(5);
    assertEquals(25, state.player("Alice").currentBet());

    setup(limits(25, null));
    bet(10_000);
    assertEquals(10_000, state.player("Alice").currentBet(),
        "no maxBet → no upper clamp");
  }

  @Test
  void execute_OnlyMaxBetParam_ClampHighNotLow() {
    setup(limits(null, 100));

    bet(10_000);
    assertEquals(100, state.player("Alice").currentBet());

    setup(limits(null, 100));
    bet(0);
    assertEquals(0, state.player("Alice").currentBet(),
        "no minBet → no lower clamp");
  }

  @Test
  void execute_BetWithInterpolatedAmount_StillClampedToMax() {
    setup(limits(10, 500));
    state.setVariable("amount", 1_000);

    executor.execute(new Step.Action("bet",
        Map.of("player", "Alice", "amount", "$amount")));

    assertEquals(500, state.player("Alice").currentBet(),
        "interpolated amount must also be clamped");
  }

  @Test
  void execute_BetAtMinOrMax_UsesExactBoundary() {
    setup(limits(10, 500));

    bet(10);
    assertEquals(10, state.player("Alice").currentBet());

    setup(limits(10, 500));
    bet(500);
    assertEquals(500, state.player("Alice").currentBet());
  }
}
