package oogasalad.model.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.interpreter.ActionExecutor;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.interpreter.GameflowInterpreter;
import oogasalad.model.interpreter.InterpreterEvent;
import oogasalad.model.runtime.GameState;

/**
 * Game engine for authored (JSON-defined) games. Wraps the gameflow interpreter and exposes a
 * reactive interface compatible with the existing controller layer.
 *
 * <p>Implements {@link StatePublisher} and {@link EventPublisher} so the existing
 * {@link oogasalad.controller.GameController} can observe it without changes.
 */
public class AuthoredGameEngine implements EventPublisher {

  private final GameDefinition definition;
  private final GameState gameState;
  private final GameflowInterpreter interpreter;
  private final ExpressionEvaluator evaluator;
  private final GameEventPublisher eventPublisher = new GameEventPublisher();
  private final List<Consumer<GameState>> stateListeners = new ArrayList<>();
  private BiConsumer<String, Runnable> phaseTransitionScheduler = (phase, run) -> run.run();
  private Consumer<Runnable> actionDelayScheduler = Runnable::run;
  private int currentPhaseIndex;

  /**
   * Creates a new authored game engine.
   *
   * @param definition the game definition loaded from JSON
   * @param playerNames human player names (provided at runtime from the UI)
   * @param random entropy source
   */
  public AuthoredGameEngine(
      GameDefinition definition, List<String> playerNames, Random random) {
    this.definition = Objects.requireNonNull(definition, "definition");
    this.gameState = new GameState(definition, playerNames, random);
    this.evaluator = new ExpressionEvaluator(gameState);
    ActionExecutor actionExecutor = new ActionExecutor(gameState, evaluator);
    this.interpreter = new GameflowInterpreter(gameState, evaluator, actionExecutor);
    this.currentPhaseIndex = 0;

    interpreter.addEventListener(this::onInterpreterEvent);
  }

  /** Starts the game by executing the first phase in the phase order. */
  public void start() {
    if (definition.phaseOrder().isEmpty()) {
      throw new RuntimeException("No phases defined in game definition");
    }
    currentPhaseIndex = 0;
    startCurrentPhase();
  }

  /**
   * Handles a player action (response to an {@code askAction} step).
   *
   * @param action the chosen action name
   * @param data additional response data (e.g. bet amount)
   */
  public void handleAction(String action, Map<String, Object> data) {
    interpreter.provideAction(action, data);
    handlePostExecution();
  }

  public GameState gameState() {
    return gameState;
  }

  public GameDefinition definition() {
    return definition;
  }

  public GameflowInterpreter interpreter() {
    return interpreter;
  }

  public ExpressionEvaluator evaluator() {
    return evaluator;
  }

  public boolean isAwaitingInput() {
    return interpreter.isAwaitingInput();
  }

  public String pendingPlayerId() {
    return interpreter.pendingPlayerId();
  }

  public List<String> allowedActions() {
    return interpreter.allowedActions();
  }

  @SuppressWarnings("unchecked")
  public Map<String, Object> pendingActionInputs() {
    return interpreter.pendingActionInputs();
  }

  /**
   * Sets a scheduler that controls how phase transitions happen. The scheduler receives the
   * next phase name and a {@link Runnable} that starts that phase. The default scheduler
   * starts phases immediately; a UI layer can replace it to introduce visual delays.
   */
  public void setPhaseTransitionScheduler(BiConsumer<String, Runnable> scheduler) {
    this.phaseTransitionScheduler = Objects.requireNonNull(scheduler, "scheduler");
  }

  /**
   * Sets a scheduler that paces visual actions (deal, flip). The scheduler receives a
   * {@link Runnable} continuation and should invoke it after a short delay so the UI can
   * render each card individually. The default scheduler runs immediately (no animation).
   */
  public void setActionDelayScheduler(Consumer<Runnable> scheduler) {
    this.actionDelayScheduler = Objects.requireNonNull(scheduler, "scheduler");
  }

  /** Registers a listener for game state changes. */
  public void addStateListener(Consumer<GameState> listener) {
    stateListeners.add(Objects.requireNonNull(listener, "listener"));
  }

  @Override
  public void addEventListener(EventListener listener) {
    eventPublisher.addEventListener(listener);
  }

  @Override
  public void removeEventListener(EventListener listener) {
    eventPublisher.removeEventListener(listener);
  }

  @Override
  public void publish(GameEvent event) {
    eventPublisher.publish(event);
  }

  // ── Internal ───────────────────────────────────────────────────────────────

  private void startCurrentPhase() {
    String phaseName = definition.phaseOrder().get(currentPhaseIndex);
    interpreter.startPhase(phaseName);
    handlePostExecution();
  }

  private void handlePostExecution() {
    if (interpreter.isYieldingForDisplay()) {
      actionDelayScheduler.accept(this::continueAfterYield);
    } else {
      advanceIfNeeded();
    }
  }

  private void continueAfterYield() {
    interpreter.continueExecution();
    handlePostExecution();
  }

  private void advanceIfNeeded() {
    if (interpreter.isPhaseJumpRequested()) {
      String target = interpreter.jumpToPhase();
      int idx = definition.phaseOrder().indexOf(target);
      if (idx >= 0) {
        currentPhaseIndex = idx;
      } else {
        currentPhaseIndex = 0;
      }
      String nextPhase = definition.phaseOrder().get(currentPhaseIndex);
      phaseTransitionScheduler.accept(nextPhase, this::startCurrentPhase);
      return;
    }

    if (interpreter.isPhaseComplete() && !interpreter.isAwaitingInput()) {
      currentPhaseIndex++;
      if (currentPhaseIndex < definition.phaseOrder().size()) {
        String nextPhase = definition.phaseOrder().get(currentPhaseIndex);
        phaseTransitionScheduler.accept(nextPhase, this::startCurrentPhase);
      } else {
        publish(
            new GameEvent(
                GameEvent.Type.ROUND_RESOLVED,
                Optional.empty(),
                Optional.empty(),
                Optional.of("Game complete")));
      }
    }
  }

  private void onInterpreterEvent(InterpreterEvent event) {
    notifyStateListeners();

    switch (event.type()) {
      case AWAITING_ACTION ->
          publish(
              new GameEvent(
                  GameEvent.Type.AWAITING_NEXT_ACTION,
                  Optional.empty(),
                  Optional.ofNullable(event.playerId()),
                  Optional.of("Waiting for " + event.playerId())));
      case STATE_CHANGED ->
          publish(
              new GameEvent(
                  GameEvent.Type.ACTION_APPLIED,
                  Optional.empty(),
                  Optional.empty(),
                  Optional.of(event.detail())));
      case PHASE_STARTED ->
          publish(
              new GameEvent(
                  GameEvent.Type.TABLE_SETUP_COMPLETED,
                  Optional.empty(),
                  Optional.empty(),
                  Optional.of("Phase: " + event.detail())));
      case PHASE_COMPLETE, GAME_OVER, ACTION_EXECUTED -> {}
    }
  }

  private void notifyStateListeners() {
    for (Consumer<GameState> listener : stateListeners) {
      listener.accept(gameState);
    }
  }

}
