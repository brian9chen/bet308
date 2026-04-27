package oogasalad.model.interpreter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.authoring.Phase;
import oogasalad.model.authoring.PlayerDefinition;
import oogasalad.model.authoring.Step;
import oogasalad.model.authoring.ZoneDefinition;
import oogasalad.model.runtime.GameState;
import org.junit.jupiter.api.Test;

class GameflowInterpreterTest {

  @Test
  void startPhase_unknownName_throws() {
    GameflowInterpreter gfi = newInterpreter(singlePhaseState("p", new Phase(List.of())));
    assertThrows(RuntimeException.class, () -> gfi.startPhase("missing"));
  }

  @Test
  void startPhase_emptyPhase_emitsStartedAndComplete() {
    List<InterpreterEvent> events = new ArrayList<>();
    GameflowInterpreter gfi = newInterpreter(singlePhaseState("empty", new Phase(List.of())));
    gfi.addEventListener(events::add);
    gfi.startPhase("empty");
    assertEquals(InterpreterEvent.Type.PHASE_STARTED, events.get(0).type());
    assertEquals(InterpreterEvent.Type.PHASE_COMPLETE, events.get(1).type());
    assertTrue(gfi.isPhaseComplete());
  }

  @Test
  void provideAction_whenNotAwaitingInput_throws() {
    GameflowInterpreter gfi = newInterpreter(singlePhaseState("empty", new Phase(List.of())));
    gfi.startPhase("empty");
    assertFalse(gfi.isAwaitingInput());
    assertThrows(IllegalStateException.class, () -> gfi.provideAction("x", null));
  }

  @Test
  void singleStepMode_runsSetVarOnAdvance() {
    GameState state = stateWithPhases(
        Map.of(
            "main",
            new Phase(
                List.of(
                    new Step.Action("setVar", Map.of("variable", "flag", "value", 7))))));
    GameflowInterpreter gfi = newInterpreter(state);
    gfi.setSingleStepMode(true);
    gfi.startPhase("main");
    assertNull(state.getVariable("flag"));
    gfi.advanceOneExecutionStep();
    assertEquals(7, state.getVariable("flag"));
  }

  @Test
  void askAction_pausesUntilProvideAction() {
    GameState state =
        stateWithPhases(
            Map.of(
                "play",
                new Phase(
                    List.of(
                        new Step.Action(
                            "askAction",
                            Map.of(
                                "player",
                                "Alice",
                                "actions",
                                List.of("hit", "stand"),
                                "variable",
                                "playerPick"))))));
    GameflowInterpreter gfi = newInterpreter(state);
    gfi.startPhase("play");
    assertTrue(gfi.isAwaitingInput());
    assertEquals("Alice", gfi.pendingPlayerId());
    assertEquals(List.of("hit", "stand"), gfi.allowedActions());
    gfi.provideAction("stand", null);
    assertFalse(gfi.isAwaitingInput());
    assertEquals("stand", state.getVariable("playerPick"));
  }

  @Test
  void singleStepMode_toggles() {
    GameflowInterpreter gfi = newInterpreter(singlePhaseState("e", new Phase(List.of())));
    gfi.setSingleStepMode(true);
    assertTrue(gfi.isSingleStepMode());
    gfi.setSingleStepMode(false);
    assertFalse(gfi.isSingleStepMode());
  }

  private static GameState stateWithPhases(Map<String, Phase> phases) {
    GameDefinition def =
        new GameDefinition(
            Map.of(),
            Map.of(),
            Map.of("t", new ZoneDefinition("t", null, Map.of(), "stack", false)),
            Map.of(),
            new PlayerDefinition(null, "Player", "human", 25),
            Map.of(),
            List.of(),
            phases);
    return new GameState(def, List.of("Alice"), new Random(0));
  }

  private static GameState singlePhaseState(String name, Phase phase) {
    return stateWithPhases(Map.of(name, phase));
  }

  private static GameflowInterpreter newInterpreter(GameState state) {
    ExpressionEvaluator ev = new ExpressionEvaluator(state);
    return new GameflowInterpreter(state, ev, new ActionExecutor(state, ev));
  }
}
