package oogasalad.model.authoring;

import java.util.List;
import java.util.Map;

/**
 * A single gameflow step. Each concrete step type maps 1:1 to a JSON block type in the gameflow
 * definition.
 *
 * @author Michael Lei
 * @author Andrew Li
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
  record ForEach(String target, String variable, String where, List<Step> steps) implements Step {

    /**
     * Body steps for this loop. The same list instance is stored on the record; do not cache it
     * across replacements of the whole ForEach step.
     *
     * @return the live list backing the loop body
     */
    public List<Step> getBodySteps() {
      return steps;
    }
  }

  /**
   * Conditional branch.
   *
   * @param condition boolean expression to evaluate
   * @param thenSteps steps executed when condition is true
   * @param elseSteps steps executed when condition is false (may be empty)
   */
  record If(String condition, List<Step> thenSteps, List<Step> elseSteps) implements Step {

    /**
     * Then-branch steps. Mutations change this phase of the gameflow immediately.
     *
     * @return the live then-branch list
     */
    public List<Step> getThenSteps() {
      return thenSteps;
    }

    /**
     * Else-branch steps. May be empty. The same list instance is stored on the record.
     *
     * @return the live else-branch list
     */
    public List<Step> getElseSteps() {
      return elseSteps;
    }
  }

  /**
   * Loop that repeats while a condition holds.
   *
   * @param condition boolean expression re-evaluated before each iteration
   * @param steps body steps executed per iteration
   */
  record While(String condition, List<Step> steps) implements Step {

    /**
     * Body steps inside the loop. The same list instance is stored on the record.
     *
     * @return the live list backing the loop body
     */
    public List<Step> getBodySteps() {
      return steps;
    }
  }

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
