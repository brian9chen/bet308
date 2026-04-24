package oogasalad.model.interpreter;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import oogasalad.model.authoring.Phase;
import oogasalad.model.authoring.Procedure;
import oogasalad.model.authoring.Step;
import oogasalad.model.runtime.GameState;
import oogasalad.model.runtime.PlayerState;

/**
 * Executes a gameflow definition against a {@link GameState}. Uses an explicit frame stack to
 * support pausing at {@code askAction} steps and resuming when input is provided.
 *
 * <p>Execution flow:
 * <ol>
 *   <li>{@link #startPhase(String)} pushes the phase steps and runs until blocked</li>
 *   <li>When an {@code askAction} is reached, the interpreter pauses</li>
 *   <li>{@link #provideAction(String, Map)} supplies the response and continues</li>
 *   <li>When the phase completes, a {@link InterpreterEvent.Type#PHASE_COMPLETE} is emitted</li>
 * </ol>
 *
 * @author Michael Lei
 */
public class GameflowInterpreter {

  private static final Set<String> VISUAL_ACTIONS =
      Set.of("deal", "flip", "flipAll", "move", "moveMatching", "drawRandom", "removeGroup");

  private final GameState state;
  private final ExpressionEvaluator evaluator;
  private final ActionExecutor executor;
  private final Deque<Frame> stack = new ArrayDeque<>();
  private final List<Consumer<InterpreterEvent>> listeners = new ArrayList<>();

  private boolean awaitingInput;
  private String pendingPlayerId;
  private List<String> allowedActions;
  private String pendingResponseVariable;
  private Map<String, Object> pendingActionInputs;
  private boolean phaseJumpRequested;
  private String jumpToPhase;
  private boolean yieldingForDisplay;
  /** When true, {@link #startPhase(String)} only initializes the phase; execution advances via {@link #advanceOneExecutionStep()}. */
  private boolean singleStepMode;

  public GameflowInterpreter(
      GameState state, ExpressionEvaluator evaluator, ActionExecutor executor) {
    this.state = state;
    this.evaluator = evaluator;
    this.executor = executor;
  }

  // ── Public API ─────────────────────────────────────────────────────────────

  public void addEventListener(Consumer<InterpreterEvent> listener) {
    listeners.add(listener);
  }

  /**
   * Starts executing a named phase. Runs steps until blocked by {@code askAction} or phase
   * completion.
   */
  public void startPhase(String phaseName) {
    Phase phase = state.definition().phases().get(phaseName);
    if (phase == null) {
      throw new RuntimeException("Unknown phase: " + phaseName);
    }
    state.setCurrentPhase(phaseName);
    stack.clear();
    stack.push(new Frame(phase.steps()));
    awaitingInput = false;
    phaseJumpRequested = false;
    yieldingForDisplay = false;
    emit(new InterpreterEvent(InterpreterEvent.Type.PHASE_STARTED, phaseName));
    if (!singleStepMode) {
      runUntilBlocked();
    }
  }

  /**
   * When enabled, {@link #startPhase(String)} sets up the phase stack without running steps until
   * {@link #advanceOneExecutionStep()} (live preview stepping).
   */
  public void setSingleStepMode(boolean singleStepMode) {
    this.singleStepMode = singleStepMode;
  }

  public boolean isSingleStepMode() {
    return singleStepMode;
  }

  /**
   * Runs at most one {@code Step} (after draining completed frames). Does nothing while awaiting
   * input, yielding for display, or when a phase jump is pending.
   */
  public void advanceOneExecutionStep() {
    if (awaitingInput || yieldingForDisplay || phaseJumpRequested) {
      return;
    }
    boolean executed = false;
    while (!stack.isEmpty() && !awaitingInput && !phaseJumpRequested && !yieldingForDisplay
        && !executed) {
      Frame frame = stack.peek();
      if (frame.isDone()) {
        stack.pop();
        if (!stack.isEmpty()) {
          handleFrameCompletion();
        }
        continue;
      }
      Step step = frame.current();
      executeStep(step, frame);
      executed = true;
    }
    if (stack.isEmpty() && !phaseJumpRequested && !yieldingForDisplay) {
      emit(new InterpreterEvent(InterpreterEvent.Type.PHASE_COMPLETE, state.currentPhase()));
    }
  }

  /**
   * Provides a response to a pending {@code askAction} and continues execution.
   *
   * @param action the chosen action name (e.g. "hit", "stand", "bet")
   * @param actionData additional response data (e.g. bet amount)
   */
  public void provideAction(String action, Map<String, Object> actionData) {
    if (!awaitingInput) {
      throw new IllegalStateException("Not awaiting input");
    }
    awaitingInput = false;
    String responseVar = pendingResponseVariable;
    String actorId = pendingPlayerId;
    state.setVariable(pendingResponseVariable, action);
    if (actionData != null) {
      for (Map.Entry<String, Object> entry : actionData.entrySet()) {
        state.setVariable(entry.getKey(), entry.getValue());
      }
    }
    runUntilBlocked();
    recordPokerSeatBettingAction(actorId, responseVar, action);
  }

  /** Returns the variable name that the last {@code askAction} will store its response into. */
  public String pendingResponseVariable() {
    return pendingResponseVariable;
  }

  public boolean isAwaitingInput() {
    return awaitingInput;
  }

  public String pendingPlayerId() {
    return pendingPlayerId;
  }

  public List<String> allowedActions() {
    return allowedActions;
  }

  /**
   * Returns the input metadata for the pending askAction, or null if none was specified.
   * The map is keyed by action name, values describe required inputs per action.
   */
  @SuppressWarnings("unchecked")
  public Map<String, Object> pendingActionInputs() {
    return pendingActionInputs;
  }

  public boolean isPhaseJumpRequested() {
    return phaseJumpRequested;
  }

  public String jumpToPhase() {
    return jumpToPhase;
  }

  public boolean isPhaseComplete() {
    return stack.isEmpty() && !awaitingInput;
  }

  /** Returns true if the interpreter paused to let the UI render a visual action (e.g. deal). */
  public boolean isYieldingForDisplay() {
    return yieldingForDisplay;
  }

  /** Resumes execution after a display yield. */
  public void continueExecution() {
    yieldingForDisplay = false;
    runUntilBlocked();
  }

  // ── Execution loop ─────────────────────────────────────────────────────────

  private void runUntilBlocked() {
    while (!stack.isEmpty() && !awaitingInput && !phaseJumpRequested && !yieldingForDisplay) {
      Frame frame = stack.peek();

      if (frame.isDone()) {
        stack.pop();
        if (!stack.isEmpty()) {
          handleFrameCompletion();
        }
        continue;
      }

      Step step = frame.current();
      executeStep(step, frame);
    }

    if (stack.isEmpty() && !phaseJumpRequested && !yieldingForDisplay) {
      emit(new InterpreterEvent(InterpreterEvent.Type.PHASE_COMPLETE, state.currentPhase()));
    }
  }

  private void handleFrameCompletion() {
    Frame parent = stack.peek();
    if (parent.onChildComplete != null) {
      parent.onChildComplete.run();
    }
  }

  private void executeStep(Step step, Frame frame) {
    switch (step) {
      case Step.Action a -> executeAction(a, frame);
      case Step.ForEach f -> executeForEach(f, frame);
      case Step.If i -> executeIf(i, frame);
      case Step.While w -> executeWhile(w, frame);
      case Step.Call c -> executeCall(c, frame);
    }
  }

  // ── Step execution ─────────────────────────────────────────────────────────

  private void executeAction(Step.Action action, Frame frame) {
    if ("askAction".equals(action.action())) {
      handleAskAction(action, frame);
      return;
    }
    if ("gotoPhase".equals(action.action())) {
      phaseJumpRequested = true;
      jumpToPhase = resolveString(action.params().get("phase"));
      frame.advance();
      return;
    }

    Step.Action resolved = resolveActionParams(action);
    executor.execute(resolved);
    frame.advance();
    emit(new InterpreterEvent(InterpreterEvent.Type.STATE_CHANGED, action.action()));
    if (VISUAL_ACTIONS.contains(action.action())) {
      yieldingForDisplay = true;
    }
  }

  @SuppressWarnings("unchecked")
  private void handleAskAction(Step.Action action, Frame frame) {
    pendingPlayerId = resolveString(action.params().get("player"));
    Object actionsParam = action.params().get("actions");
    if (actionsParam instanceof List<?> list) {
      allowedActions = list.stream().map(String::valueOf).toList();
    } else {
      allowedActions = List.of();
    }
    pendingResponseVariable =
        resolveString(action.params().getOrDefault("variable", "response"));
    Object inputsMeta = action.params().get("actionInputs");
    pendingActionInputs = inputsMeta instanceof Map<?, ?> m ? (Map<String, Object>) m : null;
    state.setActivePlayerId(pendingPlayerId);
    awaitingInput = true;

    frame.advance();

    emit(
        new InterpreterEvent(
            InterpreterEvent.Type.AWAITING_ACTION,
            pendingResponseVariable,
            pendingPlayerId,
            allowedActions));
  }

  private void executeForEach(Step.ForEach forEach, Frame frame) {
    List<Object> items = resolveCollection(forEach.target(), forEach.where());
    Iterator<Object> iter = items.iterator();

    if (!iter.hasNext()) {
      frame.advance();
      return;
    }

    bindIterationVariable(forEach.variable(), iter.next());
    stack.push(new Frame(forEach.steps()));

    frame.onChildComplete =
        () -> {
          if (iter.hasNext()) {
            bindIterationVariable(forEach.variable(), iter.next());
            stack.push(new Frame(forEach.steps()));
          } else {
            frame.onChildComplete = null;
            frame.advance();
          }
        };
  }

  private void executeIf(Step.If ifStep, Frame frame) {
    boolean condition = evaluator.evaluateBoolean(ifStep.condition());
    List<Step> branch = condition ? ifStep.thenSteps() : ifStep.elseSteps();
    frame.advance();

    if (branch != null && !branch.isEmpty()) {
      stack.push(new Frame(branch));
    }
  }

  private void executeWhile(Step.While whileStep, Frame frame) {
    if (!evaluator.evaluateBoolean(whileStep.condition())) {
      frame.advance();
      return;
    }

    stack.push(new Frame(whileStep.steps()));

    frame.onChildComplete =
        () -> {
          if (evaluator.evaluateBoolean(whileStep.condition())) {
            stack.push(new Frame(whileStep.steps()));
          } else {
            frame.onChildComplete = null;
            frame.advance();
          }
        };
  }

  private void executeCall(Step.Call call, Frame frame) {
    Procedure proc = state.definition().procedures().get(call.procedure());
    if (proc == null) {
      throw new RuntimeException("Unknown procedure: " + call.procedure());
    }
    if (call.args() != null) {
      for (Map.Entry<String, Object> entry : call.args().entrySet()) {
        Object val = entry.getValue();
        if (val instanceof String s) {
          state.setVariable(entry.getKey(), evaluator.interpolate(s));
        } else {
          state.setVariable(entry.getKey(), val);
        }
      }
    }
    frame.advance();
    stack.push(new Frame(proc.steps()));
  }

  public ActionExecutor executor() {
    return executor;
  }

  public ExpressionEvaluator expressionEvaluator() {
    return evaluator;
  }

  /**
   * Pushes a single-step frame onto the top of the execution stack so {@code step} runs next,
   * before execution returns to the current frame's remaining steps.
   *
   * <p>Exposed for {@link oogasalad.model.engine.effects.CardEffectHandler card effect handlers}
   * (via {@code CardEffectContext#enqueue}) that need to inject follow-up steps — e.g. an
   * {@code askAction} for the UNO wild-card color prompt — without reaching into interpreter
   * internals. Because the new frame lands on top of the stack, the caller's {@code frame.advance()}
   * happens against its own frame untouched, so execution resumes at the correct position once the
   * injected step finishes.
   */
  public void enqueueStep(Step step) {
    Objects.requireNonNull(step, "step");
    stack.push(new Frame(List.of(step)));
  }

  // ── Helpers ────────────────────────────────────────────────────────────────

  @SuppressWarnings("unchecked")
  private void bindIterationVariable(String variable, Object item) {
    if (item instanceof Map<?, ?> map) {
      state.setVariable(variable, map);
      for (Map.Entry<?, ?> e : map.entrySet()) {
        state.setVariable(variable + "." + e.getKey(), e.getValue());
      }
    } else {
      state.setVariable(variable, item);
    }
  }

  /**
   * Same iteration as legacy {@code players} target: {@link GameState#players()} map order.
   */
  private List<Object> resolvePlayersInMapOrder(String where) {
    List<Object> result = new ArrayList<>();
    for (PlayerState ps : state.players().values()) {
      addPlayerLoopItem(ps, where, result);
    }
    return result;
  }

  /**
   * Clockwise from a phase-dependent seat, aligned with {@link GameState#turnOrder()} and
   * {@code playerAt(...)} blind posting:
   * <ul>
   *   <li><b>Heads-up ({@code n == 2})</b>: preflop starts at the small blind / dealer button
   *       ({@code dealerButtonIndex}); post-flop starts at the big blind ({@code dealerButtonIndex + 1}),
   *       matching standard HU. {@code postBlinds} must assign SB to {@code playerAt(dealerButtonIndex)}.
   *   <li><b>Preflop, 3+</b>: UTG first ({@code dealerButtonIndex + 3}; for {@code n == 3} this is the button).
   *   <li><b>Post-flop, 3+</b>: small blind first ({@code dealerButtonIndex + 1}).
   * </ul>
   */
  private List<Object> resolvePlayersInBettingOrder(String where) {
    List<String> order = state.turnOrder();
    int n = order.size();
    List<Object> result = new ArrayList<>();
    if (n == 0) {
      return result;
    }
    int d = 0;
    Object dbObj = state.getVariable("dealerButtonIndex");
    if (dbObj instanceof Number num) {
      d = num.intValue();
    }
    String phase = state.currentPhase();
    boolean preflop = phase != null && "preFlop".equals(phase);
    int start = bettingRoundStartIndex(d, n, preflop);
    for (int k = 0; k < n; k++) {
      String pid = order.get(floorMod(start + k, n));
      PlayerState ps = state.players().get(pid);
      if (ps != null) {
        addPlayerLoopItem(ps, where, result);
      }
    }
    return result;
  }

  private static int bettingRoundStartIndex(int dealerButtonIndex, int n, boolean preflop) {
    int d = dealerButtonIndex;
    if (n == 2) {
      return preflop ? floorMod(d, n) : floorMod(d + 1, n);
    }
    if (preflop) {
      return floorMod(d + 3, n);
    }
    return floorMod(d + 1, n);
  }

  private void addPlayerLoopItem(PlayerState ps, String where, List<Object> result) {
    Map<String, Object> map = new LinkedHashMap<>();
    map.put("id", ps.playerId());
    map.put("role", ps.role());
    map.put("type", ps.type());
    map.put("balance", ps.balance());
    map.put("currentBet", ps.currentBet());
    map.put("score", ps.score());
    map.put("active", ps.isActive());

    if (where != null) {
      state.setVariable("player", map);
      state.setVariable("player.id", ps.playerId());
      state.setVariable("player.role", ps.role());
      state.setVariable("player.type", ps.type());
      if (!evaluator.evaluateBoolean(where)) {
        return;
      }
    }
    result.add(map);
  }

  private static int floorMod(int x, int n) {
    return ((x % n) + n) % n;
  }

  @SuppressWarnings("unchecked")
  private List<Object> resolveCollection(String target, String where) {
    if (target.startsWith("range(")) {
      String inner = target.substring(6, target.length() - 1);
      int n = (int) evaluator.evaluateNumber(inner);
      List<Object> result = new ArrayList<>();
      for (int i = 0; i < n; i++) {
        result.add(i);
      }
      return result;
    }

    if ("players".equals(target)) {
      return resolvePlayersInMapOrder(where);
    }

    if ("playersBettingOrder".equals(target)) {
      return resolvePlayersInBettingOrder(where);
    }

    Object resolved = evaluator.evaluate(target);
    if (resolved instanceof List<?> list) {
      return new ArrayList<>((List<Object>) list);
    }
    return List.of();
  }

  private Step.Action resolveActionParams(Step.Action action) {
    Map<String, Object> resolved = new LinkedHashMap<>();
    for (Map.Entry<String, Object> entry : action.params().entrySet()) {
      Object val = entry.getValue();
      if (val instanceof String s) {
        resolved.put(entry.getKey(), evaluator.interpolate(s));
      } else {
        resolved.put(entry.getKey(), val);
      }
    }
    return new Step.Action(action.action(), resolved);
  }

  private String resolveString(Object value) {
    if (value == null) {
      return null;
    }
    return evaluator.interpolate(String.valueOf(value));
  }

  /**
   * Records the seat's last betting action after {@code askAction} resolves
   * (fold / check / call / raise).
   */
  private void recordPokerSeatBettingAction(
      String playerId, String responseVar, String action) {
    if (playerId == null || action == null) {
      return;
    }
    if (!"pokerAction".equals(responseVar) && !"respondAction".equals(responseVar)) {
      return;
    }
    String a = action.toLowerCase(Locale.ROOT);
    switch (a) {
      case "fold" -> state.setSeatBettingAction(playerId, "fold", null);
      case "check" -> state.setSeatBettingAction(playerId, "check", null);
      case "call", "raise" -> {
        int committed = state.player(playerId).currentBet();
        state.setSeatBettingAction(playerId, "bet", committed);
      }
      default -> { /* ignore: e.g. playAgain */ }
    }
  }

  private void emit(InterpreterEvent event) {
    for (Consumer<InterpreterEvent> listener : listeners) {
      listener.accept(event);
    }
  }

  // ── Frame ──────────────────────────────────────────────────────────────────

  private static class Frame {
    final List<Step> steps;
    int index;
    Runnable onChildComplete;

    Frame(List<Step> steps) {
      this.steps = steps;
      this.index = 0;
    }

    boolean isDone() {
      return index >= steps.size();
    }

    Step current() {
      return steps.get(index);
    }

    void advance() {
      index++;
    }
  }
}
