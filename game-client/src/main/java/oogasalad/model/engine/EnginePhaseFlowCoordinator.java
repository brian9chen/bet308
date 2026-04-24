package oogasalad.model.engine;

import java.util.function.BiConsumer;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.interpreter.GameflowInterpreter;

/**
 * Encapsulates authored-engine phase progression and preview pause state.
 *
 * @author Allen Yao
 */
final class EnginePhaseFlowCoordinator {

  private final GameDefinition definition;
  private int currentPhaseIndex;
  private boolean previewPauseBetweenPhases;
  private boolean previewAwaitingPhaseStart;

  EnginePhaseFlowCoordinator(GameDefinition definition) {
    this.definition = definition;
    this.currentPhaseIndex = 0;
  }

  void resetForStart() {
    previewAwaitingPhaseStart = false;
    currentPhaseIndex = 0;
  }

  void setPreviewPauseBetweenPhases(boolean previewPauseBetweenPhases) {
    this.previewPauseBetweenPhases = previewPauseBetweenPhases;
  }

  boolean isPreviewAwaitingPhaseStart() {
    return previewAwaitingPhaseStart;
  }

  String previewUpcomingPhaseName() {
    if (!previewAwaitingPhaseStart || definition.phaseOrder().isEmpty()) {
      return null;
    }
    if (currentPhaseIndex < 0 || currentPhaseIndex >= definition.phaseOrder().size()) {
      return null;
    }
    return definition.phaseOrder().get(currentPhaseIndex);
  }

  boolean consumePreviewAwaitingPhaseStart() {
    if (!previewAwaitingPhaseStart) {
      return false;
    }
    previewAwaitingPhaseStart = false;
    return true;
  }

  String currentPhaseName() {
    return definition.phaseOrder().get(currentPhaseIndex);
  }

  void advanceIfNeeded(
      GameflowInterpreter interpreter,
      BiConsumer<String, Runnable> phaseTransitionScheduler,
      Runnable startCurrentPhase,
      Runnable notifyStateListeners,
      Runnable onGameComplete) {
    if (interpreter.isPhaseJumpRequested()) {
      previewAwaitingPhaseStart = false;
      String target = interpreter.jumpToPhase();
      int idx = definition.phaseOrder().indexOf(target);
      currentPhaseIndex = idx >= 0 ? idx : 0;
      String nextPhase = definition.phaseOrder().get(currentPhaseIndex);
      phaseTransitionScheduler.accept(nextPhase, startCurrentPhase);
      return;
    }

    if (interpreter.isPhaseComplete() && !interpreter.isAwaitingInput()) {
      currentPhaseIndex++;
      if (currentPhaseIndex < definition.phaseOrder().size()) {
        if (previewPauseBetweenPhases) {
          previewAwaitingPhaseStart = true;
          notifyStateListeners.run();
        } else {
          String nextPhase = definition.phaseOrder().get(currentPhaseIndex);
          phaseTransitionScheduler.accept(nextPhase, startCurrentPhase);
        }
      } else {
        onGameComplete.run();
      }
    }
  }
}
