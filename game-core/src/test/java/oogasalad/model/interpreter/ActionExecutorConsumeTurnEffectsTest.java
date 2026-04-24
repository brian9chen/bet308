package oogasalad.model.interpreter;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import oogasalad.model.authoring.CardTemplate;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.Step;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.runtime.CardInstance;
import oogasalad.model.runtime.GameState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Covers the {@code consumeTurnEffects} action that auto-applies skip and draw-penalty flags set
 * by card effects so authors don't have to re-implement the matching if/else blocks in every
 * game's phase JSON.
 *
 * <p>The fixture uses a tiny three-player state with per-player hand zones so the test can assert
 * both the zone side-effects (penalty draws) and the turn-index bookkeeping.
 */
class ActionExecutorConsumeTurnEffectsTest {

  private static final String PLAIN_TYPE = "plainCard";

  private GameState state;
  private ActionExecutor executor;

  @BeforeEach
  void setUp() {
    Map<String, CardTemplate> cardTypes = new LinkedHashMap<>();
    cardTypes.put(PLAIN_TYPE,
        new CardTemplate(PLAIN_TYPE, "Plain", "red", "Plain", "red", List.of(), List.of(), "", ""));

    Map<String, ZoneDefinition> zones = new LinkedHashMap<>();
    zones.put("drawPile",
        new ZoneDefinition("drawPile", null, Map.of(), "stack", false));
    zones.put("hand",
        new ZoneDefinition("hand", null, Map.of(), "stack", true));

    GameDefinition def = new GameDefinition(
        cardTypes,
        Map.of(),
        zones,
        Map.of(),
        new PlayerDefinition(null, "Player", "human", 0),
        new LinkedHashMap<>(),
        List.of(),
        Map.of(),
        Map.of(),
        null,
        null,
        Map.of(),
        null,
        Map.of());

    state = new GameState(def, List.of("Alice", "Bob", "Carol"), new Random(0));
    state.setActivePlayerId("Alice");
    state.setVariable("turnIndex", 0);
    state.setVariable("direction", 1);
    state.setVariable("skipNext", false);
    state.setVariable("drawPenalty", 0);

    ExpressionEvaluator evaluator = new ExpressionEvaluator(state);
    executor = new ActionExecutor(state, evaluator);
  }

  @Test
  void consumeTurnEffects_skipNextTrue_advancesTurnAndClearsFlag() {
    state.setVariable("skipNext", true);

    executor.execute(new Step.Action("consumeTurnEffects", Map.of(
        "skipVariable", "skipNext",
        "drawPenaltyVariable", "drawPenalty",
        "directionVariable", "direction")));

    assertEquals(1, state.getVariable("turnIndex"));
    assertEquals(false, state.getVariable("skipNext"));
  }

  @Test
  void consumeTurnEffects_skipNextFalseAndNoPenalty_isNoOp() {
    executor.execute(new Step.Action("consumeTurnEffects", Map.of(
        "skipVariable", "skipNext",
        "drawPenaltyVariable", "drawPenalty",
        "directionVariable", "direction")));

    assertEquals(0, state.getVariable("turnIndex"));
    assertEquals(false, state.getVariable("skipNext"));
    assertEquals(0, state.getVariable("drawPenalty"));
  }

  @Test
  void consumeTurnEffects_drawPenalty_drawsIntoCurrentPlayerHandAndAdvances() {
    seedDrawPile(5);
    state.setVariable("drawPenalty", 2);

    executor.execute(new Step.Action("consumeTurnEffects", Map.of(
        "skipVariable", "skipNext",
        "drawPenaltyVariable", "drawPenalty",
        "directionVariable", "direction")));

    assertEquals(2, state.zone("hand_Alice").size(),
        "penalty cards should land in the current player's hand");
    assertEquals(3, state.zone("drawPile").size());
    assertEquals(0, state.getVariable("drawPenalty"));
    assertEquals(1, state.getVariable("turnIndex"),
        "turn should advance after consuming the penalty");
  }

  @Test
  void consumeTurnEffects_chainedSkipThenPenalty_settlesBothBeforeReturning() {
    seedDrawPile(5);
    state.setVariable("skipNext", true);
    state.setVariable("drawPenalty", 1);

    executor.execute(new Step.Action("consumeTurnEffects", Map.of(
        "skipVariable", "skipNext",
        "drawPenaltyVariable", "drawPenalty",
        "directionVariable", "direction")));

    // Alice gets skipped, Bob pays the penalty, turn advances to Carol.
    assertEquals(false, state.getVariable("skipNext"));
    assertEquals(0, state.getVariable("drawPenalty"));
    assertEquals(0, state.zone("hand_Alice").size());
    assertEquals(1, state.zone("hand_Bob").size());
    assertEquals(2, state.getVariable("turnIndex"));
  }

  @Test
  void consumeTurnEffects_reverseDirection_advancesNegatively() {
    state.setVariable("turnIndex", 2);
    state.setVariable("direction", -1);
    state.setVariable("skipNext", true);

    executor.execute(new Step.Action("consumeTurnEffects", Map.of(
        "skipVariable", "skipNext",
        "drawPenaltyVariable", "drawPenalty",
        "directionVariable", "direction")));

    assertEquals(1, state.getVariable("turnIndex"));
  }

  @Test
  void consumeTurnEffects_omittedVariables_isNoOp() {
    seedDrawPile(3);
    state.setVariable("skipNext", true);
    state.setVariable("drawPenalty", 2);

    // Neither var declared — action must leave state untouched rather than blowing up.
    executor.execute(new Step.Action("consumeTurnEffects", Map.of()));

    assertEquals(0, state.getVariable("turnIndex"));
    assertEquals(true, state.getVariable("skipNext"));
    assertEquals(2, state.getVariable("drawPenalty"));
    assertEquals(0, state.zone("hand_Alice").size());
  }

  @Test
  void consumeTurnEffects_drawPenalty_toDealerHand_doesNotAdvanceTurn() {
    Map<String, CardTemplate> cardTypes = new LinkedHashMap<>();
    cardTypes.put(PLAIN_TYPE,
        new CardTemplate(PLAIN_TYPE, "Plain", "red", "Plain", "red", List.of(), List.of(), "", ""));

    Map<String, ZoneDefinition> zones = new LinkedHashMap<>();
    zones.put("drawPile", new ZoneDefinition("drawPile", null, Map.of(), "stack", false));
    zones.put("hand", new ZoneDefinition("hand", null, Map.of(), "stack", true));
    zones.put("dealerHand", new ZoneDefinition("dealerHand", null, Map.of(), "stack", false));

    GameDefinition def = new GameDefinition(
        cardTypes,
        Map.of(),
        zones,
        Map.of(),
        new PlayerDefinition(null, "Player", "human", 0),
        new LinkedHashMap<>(),
        List.of(),
        Map.of(),
        Map.of(),
        null,
        null,
        Map.of(),
        null,
        Map.of());

    GameState st = new GameState(def, List.of("Alice", "Bob"), new Random(0));
    st.setVariable("turnIndex", 0);
    st.setVariable("direction", 1);
    st.setVariable("drawPenalty", 2);
    for (int i = 0; i < 5; i++) {
      st.zone("drawPile").addToTop(st.createCardInstance(PLAIN_TYPE, false));
    }

    ActionExecutor ex = new ActionExecutor(st, new ExpressionEvaluator(st));
    ex.execute(new Step.Action("consumeTurnEffects", Map.of(
        "drawPenaltyVariable", "drawPenalty",
        "directionVariable", "direction",
        "handZone", "dealerHand")));

    assertEquals(0, st.getVariable("turnIndex"),
        "penalty redirected to dealer must not skip the current seat");
    assertEquals(2, st.zone("dealerHand").size());
    assertEquals(0, st.getVariable("drawPenalty"));
    assertEquals(0, st.zone("hand_Alice").size());
  }

  @Test
  void consumeTurnEffects_customDrawSourceAndHandTemplate_usesProvidedZones() {
    // Swap in bespoke zone names to verify the action isn't hardcoded to UNO's conventions.
    Map<String, ZoneDefinition> zones = new LinkedHashMap<>();
    zones.put("stockpile",
        new ZoneDefinition("stockpile", null, Map.of(), "stack", false));
    zones.put("rack",
        new ZoneDefinition("rack", null, Map.of(), "stack", true));
    GameDefinition def = new GameDefinition(
        Map.of(PLAIN_TYPE,
            new CardTemplate(PLAIN_TYPE, "Plain", "red", "Plain", "red", List.of(), List.of(), "",
                "")),
        Map.of(),
        zones,
        Map.of(),
        new PlayerDefinition(null, "Player", "human", 0),
        new LinkedHashMap<>(),
        List.of(),
        Map.of(),
        Map.of(),
        null,
        null,
        Map.of(),
        null,
        Map.of());
    GameState alt = new GameState(def, List.of("Alice", "Bob"), new Random(0));
    alt.setVariable("turnIndex", 0);
    alt.setVariable("direction", 1);
    alt.setVariable("pendingDraw", 2);
    for (int i = 0; i < 3; i++) {
      alt.zone("stockpile").addToTop(alt.createCardInstance(PLAIN_TYPE, false));
    }
    ActionExecutor altExec = new ActionExecutor(alt, new ExpressionEvaluator(alt));

    altExec.execute(new Step.Action("consumeTurnEffects", Map.of(
        "drawPenaltyVariable", "pendingDraw",
        "directionVariable", "direction",
        "drawSource", "stockpile",
        "handZone", "rack_{player}")));

    assertEquals(2, alt.zone("rack_Alice").size());
    assertEquals(1, alt.zone("stockpile").size());
    assertEquals(1, alt.getVariable("turnIndex"));
  }

  private void seedDrawPile(int count) {
    for (int i = 0; i < count; i++) {
      CardInstance ci = state.createCardInstance(PLAIN_TYPE, false);
      state.zone("drawPile").addToTop(ci);
    }
  }
}
