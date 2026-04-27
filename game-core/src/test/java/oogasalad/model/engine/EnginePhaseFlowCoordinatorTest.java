package oogasalad.model.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.interpreter.GameflowInterpreter;
import org.junit.jupiter.api.Test;

class EnginePhaseFlowCoordinatorTest {

  private static GameDefinition definitionWithPhases(List<String> phaseOrder) {
    return new GameDefinition(
        Map.of(), Map.of(), Map.of(), Map.of(), null, Map.of(), phaseOrder, Map.of());
  }

  @Test
  void resetForStart_AfterPause_ClearsAwaitingFlagAndIndex() {
    EnginePhaseFlowCoordinator coord =
        new EnginePhaseFlowCoordinator(definitionWithPhases(List.of("setup", "play")));
    coord.setPreviewPauseBetweenPhases(true);

    coord.resetForStart();

    assertFalse(coord.isPreviewAwaitingPhaseStart());
    assertEquals("setup", coord.currentPhaseName());
  }

  @Test
  void previewUpcomingPhaseName_NotAwaiting_ReturnsNull() {
    EnginePhaseFlowCoordinator coord =
        new EnginePhaseFlowCoordinator(definitionWithPhases(List.of("setup", "play")));
    assertNull(coord.previewUpcomingPhaseName());
  }

  @Test
  void previewUpcomingPhaseName_AwaitingButPhaseOrderEmpty_ReturnsNull() {
    GameflowInterpreter interpreter = mock(GameflowInterpreter.class);
    when(interpreter.isPhaseJumpRequested()).thenReturn(false);
    when(interpreter.isPhaseComplete()).thenReturn(true);
    when(interpreter.isAwaitingInput()).thenReturn(false);

    EnginePhaseFlowCoordinator coord =
        new EnginePhaseFlowCoordinator(definitionWithPhases(List.of("setup", "play")));
    coord.setPreviewPauseBetweenPhases(true);

    coord.advanceIfNeeded(interpreter, (n, r) -> r.run(), () -> {}, () -> {});

    assertTrue(coord.isPreviewAwaitingPhaseStart());

    EnginePhaseFlowCoordinator coord2 =
        new EnginePhaseFlowCoordinator(definitionWithPhases(List.of()));
    coord2.setPreviewPauseBetweenPhases(true);
    assertNull(coord2.previewUpcomingPhaseName());
  }

  @Test
  void consumePreviewAwaitingPhaseStart_NotAwaiting_ReturnsFalse() {
    EnginePhaseFlowCoordinator coord =
        new EnginePhaseFlowCoordinator(definitionWithPhases(List.of("setup", "play")));
    assertFalse(coord.consumePreviewAwaitingPhaseStart());
  }

  @Test
  void advanceIfNeeded_PhaseJumpRequested_JumpsToTargetPhaseAndSchedules() {
    EnginePhaseFlowCoordinator coord =
        new EnginePhaseFlowCoordinator(definitionWithPhases(List.of("setup", "play", "score")));
    GameflowInterpreter interpreter = mock(GameflowInterpreter.class);
    when(interpreter.isPhaseJumpRequested()).thenReturn(true);
    when(interpreter.jumpToPhase()).thenReturn("score");

    AtomicReference<String> scheduledPhase = new AtomicReference<>();
    AtomicBoolean started = new AtomicBoolean();

    coord.advanceIfNeeded(interpreter, (phase, run) -> {
      scheduledPhase.set(phase);
      run.run();
    }, () -> started.set(true), () -> {});

    assertEquals("score", scheduledPhase.get());
    assertTrue(started.get());
    assertEquals("score", coord.currentPhaseName());
  }

  @Test
  void advanceIfNeeded_PhaseJumpToUnknownTarget_FallsBackToFirstPhase() {
    EnginePhaseFlowCoordinator coord =
        new EnginePhaseFlowCoordinator(definitionWithPhases(List.of("setup", "play")));
    GameflowInterpreter interpreter = mock(GameflowInterpreter.class);
    when(interpreter.isPhaseJumpRequested()).thenReturn(true);
    when(interpreter.jumpToPhase()).thenReturn("doesNotExist");

    AtomicReference<String> scheduledPhase = new AtomicReference<>();
    coord.advanceIfNeeded(interpreter, (phase, run) -> scheduledPhase.set(phase), () -> {}, () -> {});

    assertEquals("setup", scheduledPhase.get());
    assertEquals("setup", coord.currentPhaseName());
  }

  @Test
  void advanceIfNeeded_PhaseCompleteWithoutPause_AdvancesAndSchedulesNextPhase() {
    EnginePhaseFlowCoordinator coord =
        new EnginePhaseFlowCoordinator(definitionWithPhases(List.of("setup", "play", "score")));
    GameflowInterpreter interpreter = mock(GameflowInterpreter.class);
    when(interpreter.isPhaseJumpRequested()).thenReturn(false);
    when(interpreter.isPhaseComplete()).thenReturn(true);
    when(interpreter.isAwaitingInput()).thenReturn(false);

    AtomicReference<String> scheduled = new AtomicReference<>();
    coord.advanceIfNeeded(interpreter, (phase, run) -> scheduled.set(phase), () -> {}, () -> {});

    assertEquals("play", scheduled.get());
    assertEquals("play", coord.currentPhaseName());
  }

  @Test
  void advanceIfNeeded_PhaseCompleteWithPause_SetsAwaitingAndNotifiesListeners() {
    EnginePhaseFlowCoordinator coord =
        new EnginePhaseFlowCoordinator(definitionWithPhases(List.of("setup", "play")));
    coord.setPreviewPauseBetweenPhases(true);
    GameflowInterpreter interpreter = mock(GameflowInterpreter.class);
    when(interpreter.isPhaseJumpRequested()).thenReturn(false);
    when(interpreter.isPhaseComplete()).thenReturn(true);
    when(interpreter.isAwaitingInput()).thenReturn(false);

    AtomicBoolean notified = new AtomicBoolean();
    coord.advanceIfNeeded(interpreter, (phase, run) -> run.run(), () -> {}, () -> notified.set(true));

    assertTrue(coord.isPreviewAwaitingPhaseStart());
    assertEquals("play", coord.previewUpcomingPhaseName());
    assertTrue(notified.get());
  }

  @Test
  void consumePreviewAwaitingPhaseStart_AfterAwait_ResetsFlagAndReturnsTrue() {
    EnginePhaseFlowCoordinator coord =
        new EnginePhaseFlowCoordinator(definitionWithPhases(List.of("a", "b")));
    coord.setPreviewPauseBetweenPhases(true);
    GameflowInterpreter interpreter = mock(GameflowInterpreter.class);
    when(interpreter.isPhaseJumpRequested()).thenReturn(false);
    when(interpreter.isPhaseComplete()).thenReturn(true);
    when(interpreter.isAwaitingInput()).thenReturn(false);
    coord.advanceIfNeeded(interpreter, (p, r) -> r.run(), () -> {}, () -> {});

    assertTrue(coord.consumePreviewAwaitingPhaseStart());
    assertFalse(coord.isPreviewAwaitingPhaseStart());
  }

  @Test
  void advanceIfNeeded_NoConditionsMet_NoSchedulerCalled() {
    EnginePhaseFlowCoordinator coord =
        new EnginePhaseFlowCoordinator(definitionWithPhases(List.of("setup", "play")));
    GameflowInterpreter interpreter = mock(GameflowInterpreter.class);
    when(interpreter.isPhaseJumpRequested()).thenReturn(false);
    when(interpreter.isPhaseComplete()).thenReturn(false);

    AtomicBoolean called = new AtomicBoolean();
    coord.advanceIfNeeded(interpreter, (p, r) -> called.set(true), () -> {}, () -> {});

    assertFalse(called.get());
  }

  @Test
  void advanceIfNeeded_LastPhaseComplete_DoesNotIncrementBeyondEnd() {
    EnginePhaseFlowCoordinator coord =
        new EnginePhaseFlowCoordinator(definitionWithPhases(List.of("only")));
    GameflowInterpreter interpreter = mock(GameflowInterpreter.class);
    when(interpreter.isPhaseJumpRequested()).thenReturn(false);
    when(interpreter.isPhaseComplete()).thenReturn(true);
    when(interpreter.isAwaitingInput()).thenReturn(false);

    AtomicBoolean scheduled = new AtomicBoolean();
    coord.advanceIfNeeded(interpreter, (p, r) -> scheduled.set(true), () -> {}, () -> {});

    assertFalse(scheduled.get());
    assertEquals("only", coord.currentPhaseName());
  }

  @Test
  void advanceIfNeeded_AwaitingInput_DoesNotAdvance() {
    EnginePhaseFlowCoordinator coord =
        new EnginePhaseFlowCoordinator(definitionWithPhases(List.of("setup", "play")));
    GameflowInterpreter interpreter = mock(GameflowInterpreter.class);
    when(interpreter.isPhaseJumpRequested()).thenReturn(false);
    when(interpreter.isPhaseComplete()).thenReturn(true);
    when(interpreter.isAwaitingInput()).thenReturn(true);

    AtomicBoolean scheduled = new AtomicBoolean();
    coord.advanceIfNeeded(interpreter, (p, r) -> scheduled.set(true), () -> {}, () -> {});

    assertFalse(scheduled.get());
    assertEquals("setup", coord.currentPhaseName());
  }

  @Test
  void advanceIfNeeded_PhaseJumpClearsAwaitingFlag() {
    EnginePhaseFlowCoordinator coord =
        new EnginePhaseFlowCoordinator(definitionWithPhases(List.of("setup", "play", "score")));
    coord.setPreviewPauseBetweenPhases(true);
    GameflowInterpreter completedInterp = mock(GameflowInterpreter.class);
    when(completedInterp.isPhaseJumpRequested()).thenReturn(false);
    when(completedInterp.isPhaseComplete()).thenReturn(true);
    when(completedInterp.isAwaitingInput()).thenReturn(false);
    coord.advanceIfNeeded(completedInterp, (p, r) -> r.run(), () -> {}, () -> {});
    assertTrue(coord.isPreviewAwaitingPhaseStart());

    GameflowInterpreter jumpInterp = mock(GameflowInterpreter.class);
    when(jumpInterp.isPhaseJumpRequested()).thenReturn(true);
    when(jumpInterp.jumpToPhase()).thenReturn("setup");
    coord.advanceIfNeeded(jumpInterp, (p, r) -> {}, () -> {}, () -> {});

    assertFalse(coord.isPreviewAwaitingPhaseStart());
    assertEquals("setup", coord.currentPhaseName());
  }
}
