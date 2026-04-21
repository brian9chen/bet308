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
import oogasalad.model.advice.LLMAdviceEngine;
import oogasalad.model.advice.LLMAdviceEngine.AdvicePromptBuilder;
import oogasalad.model.advice.LLMAdviceResult;
import oogasalad.model.advice.LLMAdviceService;
import oogasalad.model.advice.LLMAdviceService.GameContextFactory;
import oogasalad.model.advice.poker.PokerAdvicePromptBuilder;
import oogasalad.model.advice.uno.UnoAdvicePromptBuilder;
import oogasalad.model.ai.AIDecisionResult;
import oogasalad.model.ai.AIPlayerHandler;
import oogasalad.model.ai.EnvConfig;
import oogasalad.model.ai.HandActionLog;
import oogasalad.model.ai.OpenAIClient;
import oogasalad.model.ai.poker.PokerGameContext;
import oogasalad.model.ai.uno.UnoGameContext;
import oogasalad.model.authoring.GameDefinition;
import oogasalad.model.engine.effects.CardEffectEngine;
import oogasalad.model.engine.effects.CardEffectRegistry;
import oogasalad.model.interpreter.ActionExecutor;
import oogasalad.model.interpreter.ExpressionEvaluator;
import oogasalad.model.interpreter.GameflowInterpreter;
import oogasalad.model.interpreter.InterpreterEvent;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Game engine for authored (JSON-defined) games. Wraps the gameflow interpreter and exposes a
 * reactive interface compatible with the existing controller layer.
 *
 * <p>Implements {@link StatePublisher} and {@link EventPublisher} so the existing
 * {@link oogasalad.controller.GameController} can observe it without changes.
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

  private static final Logger LOG = LogManager.getLogger(AuthoredGameEngine.class);

  private final GameDefinition definition;
  private final GameState gameState;
  private final GameflowInterpreter interpreter;
  private final ExpressionEvaluator evaluator;
  private final GameEventPublisher eventPublisher = new GameEventPublisher();
  private final List<Consumer<GameState>> stateListeners = new ArrayList<>();
  private final AIPlayerHandler aiHandler;
  private final HandActionLog adviceActionLog = new HandActionLog();
  private final LLMAdviceService llmAdviceService;
  private BiConsumer<String, Runnable> phaseTransitionScheduler = (phase, run) -> run.run();
  private Consumer<Runnable> actionDelayScheduler = Runnable::run;
  private Consumer<Runnable> aiDelayScheduler = Runnable::run;
  private AiDecisionExecutor aiDecisionExecutor =
      (decide, apply) -> apply.accept(decide.get());
  private int currentPhaseIndex;

  /** Live preview: pause after a phase completes until the user advances (next phase). */
  private boolean previewPauseBetweenPhases;
  /** True when preview is between phases and {@link #previewStepOnce()} should start the next phase. */
  private boolean previewAwaitingPhaseStart;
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
    this.aiHandler = hasAnyAIPlayers() ? new AIPlayerHandler() : null;
    this.llmAdviceService = createLLMAdviceService();
    this.currentPhaseIndex = 0;

    interpreter.addEventListener(this::onInterpreterEvent);
  }

  /** Starts the game by executing the first phase in the phase order. */
  public void start() {
    if (definition.phaseOrder().isEmpty()) {
      throw new RuntimeException("No phases defined in game definition");
    }
    previewAwaitingPhaseStart = false;
    currentPhaseIndex = 0;
    startCurrentPhase();
  }

  public void setPreviewPauseBetweenPhases(boolean previewPauseBetweenPhases) {
    this.previewPauseBetweenPhases = previewPauseBetweenPhases;
  }

  public void setPreviewDisableAiAuto(boolean previewDisableAiAuto) {
    this.previewDisableAiAuto = previewDisableAiAuto;
  }

  public boolean isPreviewAwaitingPhaseStart() {
    return previewAwaitingPhaseStart;
  }

  /** Name of the next phase when {@link #isPreviewAwaitingPhaseStart()} is true, else null. */
  public String previewUpcomingPhaseName() {
    if (!previewAwaitingPhaseStart || definition.phaseOrder().isEmpty()) {
      return null;
    }
    if (currentPhaseIndex < 0 || currentPhaseIndex >= definition.phaseOrder().size()) {
      return null;
    }
    return definition.phaseOrder().get(currentPhaseIndex);
  }

  /**
   * Advances live preview by one step: resume between-phase pause, continue after a display yield,
   * or run a single interpreter step.
   */
  public void previewStepOnce() {
    if (previewAwaitingPhaseStart) {
      previewAwaitingPhaseStart = false;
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
        recordActionForAdviceHandLog(action, data, actorId);
      }
      if (aiHandler != null && actor != null && !AIPlayerHandler.isAIPlayer(actor.type())) {
        recordHumanActionForHandLog(action, data, actorId);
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
    if (llmAdviceService == null) {
      return LLMAdviceResult.unavailable(
          "LLM advice is unavailable. Please verify API configuration.", null);
    }
    if (!interpreter.isAwaitingInput()) {
      return LLMAdviceResult.unavailable(
          "Advice is only available when the game is waiting for a player action.", null);
    }
    String pending = interpreter.pendingPlayerId();
    if (!Objects.equals(playerId, pending)) {
      return LLMAdviceResult.unavailable(
          "Advice is only available for the current pending player.", null);
    }
    PlayerState ps = gameState.players().get(playerId);
    if (ps == null) {
      return LLMAdviceResult.unavailable("Could not find player for advice request.", null);
    }
    if (AIPlayerHandler.isAIPlayer(ps.type())) {
      return LLMAdviceResult.unavailable("LLM advice is only for human players.", null);
    }
    if (legalActions == null || legalActions.isEmpty()) {
      return LLMAdviceResult.unavailable("No legal actions available for advice.", null);
    }
    return llmAdviceService.getAdvice(gameState, playerId, adviceActionLog, legalActions);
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
    String phaseName = definition.phaseOrder().get(currentPhaseIndex);
    interpreter.startPhase(phaseName);
    handlePostExecution();
  }

  private void handlePostExecution() {
    if (interpreter.isYieldingForDisplay()) {
      actionDelayScheduler.accept(this::continueAfterYield);
    } else if (interpreter.isAwaitingInput() && isCurrentPlayerAI() && !previewDisableAiAuto) {
      aiDelayScheduler.accept(this::autoResolveAIAction);
    } else {
      advanceIfNeeded();
    }
  }

  private boolean isCurrentPlayerAI() {
    if (aiHandler == null) {
      return false;
    }
    String playerId = interpreter.pendingPlayerId();
    if (playerId == null) {
      return false;
    }
    PlayerState ps = gameState.players().get(playerId);
    return ps != null && AIPlayerHandler.isAIPlayer(ps.type());
  }

  private void autoResolveAIAction() {
    String playerId = interpreter.pendingPlayerId();
    PlayerState ps = gameState.player(playerId);
    List<String> legalActions = interpreter.allowedActions();

    LOG.info("Auto-resolving AI action for '{}' (type={}) from {}", playerId, ps.type(),
        legalActions);
    Supplier<AIDecisionResult> decide = () -> {
      try {
        return aiHandler.decide(gameState, playerId, legalActions, ps.type());
      } catch (Exception e) {
        LOG.error("AI decision failed unexpectedly for '{}'", playerId, e);
        String fallback = legalActions.isEmpty() ? "fold" : legalActions.getFirst();
        return AIDecisionResult.of(fallback);
      }
    };
    Consumer<AIDecisionResult> apply =
        result ->
            handleAction(
                result.action(),
                result.actionData().isEmpty() ? null : result.actionData());
    aiDecisionExecutor.execute(decide, apply);
  }

  private LLMAdviceService createLLMAdviceService() {
    if (!EnvConfig.isPresent("API_KEY")) {
      LOG.info("No API_KEY found — LLM advice service unavailable");
      return null;
    }
    try {
      String gameName = definition.meta() != null ? definition.meta().name() : "";
      boolean isUno = gameName.toLowerCase().contains("uno");

      AdvicePromptBuilder promptBuilder = isUno
          ? new UnoAdvicePromptBuilder()
          : new PokerAdvicePromptBuilder();
      GameContextFactory contextFactory = isUno
          ? UnoGameContext::fromGameState
          : PokerGameContext::fromGameState;

      OpenAIClient client = new OpenAIClient(EnvConfig.get("API_KEY"));
      LLMAdviceEngine engine = new LLMAdviceEngine(client, promptBuilder);
      return new LLMAdviceService(engine, contextFactory);
    } catch (Exception e) {
      LOG.warn("Failed to create LLM advice service: {}", e.getMessage());
      return null;
    }
  }

  private boolean hasAnyAIPlayers() {
    if (definition.players() == null) {
      return false;
    }
    return definition.players().values().stream()
        .anyMatch(pd -> AIPlayerHandler.isAIPlayer(pd.type()));
  }

  /**
   * Mirrors AI-side logging so the hand history seen by LLM prompts includes every seat's actions,
   * not only AI decisions. Called before {@code provideAction} so amounts match pre-resolution state.
   */
  private void recordHumanActionForHandLog(
      String action, Map<String, Object> data, String playerId) {
    String phase = gameState.currentPhase();
    if (phase == null) {
      phase = "unknown";
    }
    String normalized = action == null ? "" : action.toLowerCase();

    if ("raise".equals(normalized)) {
      Integer raiseTo = extractInt(data, "raiseAmount");
      if (raiseTo != null) {
        aiHandler.recordHumanAction(playerId, normalized, raiseTo, phase);
        return;
      }
    }
    if ("call".equals(normalized)) {
      Integer tableBet = extractInt(gameState.getVariable("tableBet"), null);
      if (tableBet != null) {
        aiHandler.recordHumanAction(playerId, normalized, tableBet, phase);
        return;
      }
    }
    aiHandler.recordHumanAction(playerId, normalized, phase);
  }

  private void recordActionForAdviceHandLog(
      String action, Map<String, Object> data, String playerId) {
    String phase = gameState.currentPhase();
    if (phase == null) {
      phase = "unknown";
    }
    String normalized = action == null ? "" : action.toLowerCase();

    if ("raise".equals(normalized)) {
      Integer raiseTo = extractInt(data, "raiseAmount");
      if (raiseTo != null) {
        adviceActionLog.record(playerId, normalized, raiseTo, phase);
        return;
      }
    }
    if ("call".equals(normalized)) {
      Integer tableBet = extractInt(gameState.getVariable("tableBet"), null);
      if (tableBet != null) {
        adviceActionLog.record(playerId, normalized, tableBet, phase);
        return;
      }
    }
    adviceActionLog.record(playerId, normalized, phase);
  }

  private static Integer extractInt(Map<String, Object> data, String key) {
    if (data == null || key == null) {
      return null;
    }
    return extractInt(data.get(key), null);
  }

  private static Integer extractInt(Object value, Integer fallback) {
    if (value instanceof Number n) {
      return n.intValue();
    }
    if (value instanceof String s) {
      try {
        return (int) Double.parseDouble(s);
      } catch (NumberFormatException e) {
        return fallback;
      }
    }
    return fallback;
  }

  private void continueAfterYield() {
    interpreter.continueExecution();
    handlePostExecution();
  }

  private void advanceIfNeeded() {
    if (interpreter.isPhaseJumpRequested()) {
      previewAwaitingPhaseStart = false;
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
        if (previewPauseBetweenPhases) {
          previewAwaitingPhaseStart = true;
          notifyStateListeners();
        } else {
          String nextPhase = definition.phaseOrder().get(currentPhaseIndex);
          phaseTransitionScheduler.accept(nextPhase, this::startCurrentPhase);
        }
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
      case PHASE_STARTED -> {
        if ("setup".equals(event.detail()) && aiHandler != null) {
          aiHandler.resetHandLog();
        }
        if ("setup".equals(event.detail())) {
          adviceActionLog.clear();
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

}
