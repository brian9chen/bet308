package oogasalad.model.authoring;

import java.util.List;
import java.util.Map;

/**
 * A single gameflow step. Each concrete step type maps 1:1 to a JSON block type in the gameflow
 * definition.
 */
public sealed interface Step {

  /**
   * Iterates over a collection and executes body steps for each element.
   *
   * @param target collection to iterate: {@code "players"} or {@code "range(n)"}
   * @param variable loop variable name bound to the current element
   * @param where optional filter expression; null means no filter
   * @param steps body steps executed per element
   */
  record ForEach(String target, String variable, String where, List<Step> steps) implements Step {}

  /**
   * Conditional branch.
   *
   * @param condition boolean expression to evaluate
   * @param thenSteps steps executed when condition is true
   * @param elseSteps steps executed when condition is false (may be empty)
   */
  record If(String condition, List<Step> thenSteps, List<Step> elseSteps) implements Step {}

  /**
   * Loop that repeats while a condition holds.
   *
   * @param condition boolean expression re-evaluated before each iteration
   * @param steps body steps executed per iteration
   */
  record While(String condition, List<Step> steps) implements Step {}

  /**
   * Executes a single built-in action (deal, move, flip, bet, askAction, etc.).
   *
   * @param action action name
   * @param params action-specific parameters extracted from the JSON object
   */
  record Action(String action, Map<String, Object> params) implements Step {}

  /**
   * Invokes a named procedure with arguments.
   *
   * @param procedure procedure name
   * @param args argument map passed to the procedure
   */
  record Call(String procedure, Map<String, Object> args) implements Step {}
}
