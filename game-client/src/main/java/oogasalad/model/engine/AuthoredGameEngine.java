package oogasalad.model.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import oogasalad.model.advice.LLMAdviceResult;
import oogasalad.model.ai.AIDecisionResult;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.engine.effects.CardEffectEngine;
import oogasalad.model.engine.effects.CardEffectRegistry;
import oogasalad.model.interpreter.ActionExecutor;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.interpreter.GameflowInterpreter;
import oogasalad.model.interpreter.InterpreterEvent;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;

/**
 * Game engine for authored (JSON-defined) games. Wraps the gameflow interpreter and exposes a
 * reactive session/event interface compatible with the current view-presenter layer.
 *
 * <p>Implements {@link GameplaySession} for state/action flow and {@link EventPublisher} for
 * game-event notifications.
 *
 * @author Michael Lei
 */
public class AuthoredGameEngine implements EventPublisher, GameplaySession {

  /**
   * Runs {@code decide} (optionally on a worker thread), then invokes {@code apply} with the result
   * on the thread where {@link #handleAction} must run (e.g. JavaFX application thread).
   */
  @FunctionalInterface
  public interface AiDecisionExecutor {

    void execute(Supplier<AIDecisionResult> decide, Consumer<AIDecisionResult> apply);
  }

  private final GameDefinition definition;
  private final GameState gameState;
  private final GameflowInterpreter interpreter;
  private final ExpressionEvaluator evaluator;
  private final GameEventPublisher eventPublisher = new GameEventPublisher();
  private final List<Consumer<GameState>> stateListeners = new ArrayList<>();
  private final EngineAiTurnCoordinator aiTurnCoordinator;
  private final EngineAdviceCoordinator adviceCoordinator;
  private final EnginePhaseFlowCoordinator phaseFlowCoordinator;
  private BiConsumer<String, Runnable> phaseTransitionScheduler = (phase, run) -> run.run();
  private Consumer<Runnable> actionDelayScheduler = Runnable::run;
  private Consumer<Runnable> aiDelayScheduler = Runnable::run;
  private AiDecisionExecutor aiDecisionExecutor =
      (decide, apply) -> apply.accept(decide.get());
  /** When true, AI players do not auto-act (preview stepping). */
  private boolean previewDisableAiAuto;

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
    CardEffectEngine cardEffectEngine = new CardEffectEngine(CardEffectRegistry.withBuiltins());
    ActionExecutor actionExecutor =
        new ActionExecutor(gameState, evaluator, cardEffectEngine, step -> {});
    this.interpreter = new GameflowInterpreter(gameState, evaluator, actionExecutor);
    actionExecutor.setStepEnqueuer(interpreter::enqueueStep);
    this.aiTurnCoordinator = new EngineAiTurnCoordinator(definition);
    this.adviceCoordinator = new EngineAdviceCoordinator(definition);
    this.phaseFlowCoordinator = new EnginePhaseFlowCoordinator(definition);

    interpreter.addEventListener(this::onInterpreterEvent);
  }

  /** Starts the game by executing the first phase in the phase order. */
  public void start() {
    if (definition.phaseOrder().isEmpty()) {
      throw new RuntimeException("No phases defined in game definition");
    }
    phaseFlowCoordinator.resetForStart();
    startCurrentPhase();
  }

  public void setPreviewPauseBetweenPhases(boolean previewPauseBetweenPhases) {
    this.phaseFlowCoordinator.setPreviewPauseBetweenPhases(previewPauseBetweenPhases);
  }

  public void setPreviewDisableAiAuto(boolean previewDisableAiAuto) {
    this.previewDisableAiAuto = previewDisableAiAuto;
  }

  public boolean isPreviewAwaitingPhaseStart() {
    return phaseFlowCoordinator.isPreviewAwaitingPhaseStart();
  }

  /** Name of the next phase when {@link #isPreviewAwaitingPhaseStart()} is true, else null. */
  public String previewUpcomingPhaseName() {
    return phaseFlowCoordinator.previewUpcomingPhaseName();
  }

  /**
   * Advances live preview by one step: resume between-phase pause, continue after a display yield,
   * or run a single interpreter step.
   */
  public void previewStepOnce() {
    if (phaseFlowCoordinator.consumePreviewAwaitingPhaseStart()) {
      startCurrentPhase();
      return;
    }
    if (interpreter.isYieldingForDisplay()) {
      continueAfterYield();
      return;
    }
    if (interpreter.isAwaitingInput()) {
      return;
    }
    interpreter.advanceOneExecutionStep();
    handlePostExecution();
  }

  /**
   * Handles a player action (response to an {@code askAction} step).
   *
   * @param action the chosen action name
   * @param data additional response data (e.g. bet amount)
   */
  public void handleAction(String action, Map<String, Object> data) {
    if (interpreter.isAwaitingInput()) {
      String actorId = interpreter.pendingPlayerId();
      PlayerState actor = actorId != null ? gameState.players().get(actorId) : null;
      if (actor != null) {
        adviceCoordinator.recordAction(gameState, action, data, actorId);
      }
      if (aiTurnCoordinator.shouldRecordHumanAction(actor)) {
        aiTurnCoordinator.recordHumanActionForHandLog(gameState, action, data, actorId);
      }
    }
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

  @Override
  public ExpressionEvaluator expressionEvaluator() {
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

  public Map<String, Object> pendingActionInputs() {
    return interpreter.pendingActionInputs();
  }

  /**
   * Generates LLM advice for the current human player without applying any action.
   *
   * @param playerId player asking for advice
   * @param legalActions legal actions available at this decision point
   * @return structured advice result with recommendation and rationale
   */
  public LLMAdviceResult requestLLMAdvice(String playerId, List<String> legalActions) {
    return adviceCoordinator.requestAdvice(
        gameState,
        interpreter.isAwaitingInput(),
        interpreter.pendingPlayerId(),
        playerId,
        legalActions);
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

  /**
   * Sets a scheduler that introduces a short delay before AI actions are applied. This gives
   * the UI time to display "AI is thinking" state before the action fires. The default
   * scheduler runs immediately.
   */
  public void setAiDelayScheduler(Consumer<Runnable> scheduler) {
    this.aiDelayScheduler = Objects.requireNonNull(scheduler, "scheduler");
  }

  /**
   * Controls how AI decisions are executed relative to the UI thread. The default runs
   * {@code decide} and {@code apply} synchronously on the caller's thread.
   */
  public void setAiDecisionExecutor(AiDecisionExecutor executor) {
    this.aiDecisionExecutor = Objects.requireNonNull(executor, "executor");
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
    String phaseName = phaseFlowCoordinator.currentPhaseName();
    interpreter.startPhase(phaseName);
    handlePostExecution();
  }

  private void handlePostExecution() {
    if (interpreter.isYieldingForDisplay()) {
      actionDelayScheduler.accept(this::continueAfterYield);
    } else if (interpreter.isAwaitingInput()
        && aiTurnCoordinator.isCurrentPlayerAI(interpreter, gameState)
        && !previewDisableAiAuto) {
      aiDelayScheduler.accept(this::autoResolveAIAction);
    } else {
      advanceIfNeeded();
    }
  }

  private void autoResolveAIAction() {
    aiTurnCoordinator.autoResolveAIAction(
        interpreter,
        gameState,
        aiDecisionExecutor,
        result ->
            handleAction(
                result.action(),
                result.actionData().isEmpty() ? null : result.actionData()));
  }

  private void continueAfterYield() {
    interpreter.continueExecution();
    handlePostExecution();
  }

  private void advanceIfNeeded() {
    phaseFlowCoordinator.advanceIfNeeded(
        interpreter,
        phaseTransitionScheduler,
        this::startCurrentPhase,
        this::notifyStateListeners,
        this::publishGameCompleteEvent);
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
      case PHASE_STARTED -> {
        if ("setup".equals(event.detail())) {
          aiTurnCoordinator.resetHandLog();
        }
        if ("setup".equals(event.detail())) {
          adviceCoordinator.clearHandLog();
        }
        publish(
            new GameEvent(
                GameEvent.Type.TABLE_SETUP_COMPLETED,
                Optional.empty(),
                Optional.empty(),
                Optional.of("Phase: " + event.detail())));
      }
      case PHASE_COMPLETE, GAME_OVER, ACTION_EXECUTED -> {}
    }
  }

  private void notifyStateListeners() {
    for (Consumer<GameState> listener : stateListeners) {
      listener.accept(gameState);
    }
  }

  private void publishGameCompleteEvent() {
    publish(
        new GameEvent(
            GameEvent.Type.ROUND_RESOLVED,
            Optional.empty(),
            Optional.empty(),
            Optional.of("Game complete")));
  }

}
